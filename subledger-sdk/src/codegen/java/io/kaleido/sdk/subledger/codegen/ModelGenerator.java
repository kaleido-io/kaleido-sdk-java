// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package io.kaleido.sdk.subledger.codegen;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.yaml.snakeyaml.LoaderOptions;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Generates the Subledger's model types from its OpenAPI document: one fluent class for each
 * schema that a bulk upsert takes as an item, or that a bulk upsert or query returns as a row,
 * and for each schema those refer to. {@link SectionMethods} adds a method for each section to
 * the bulk types.
 *
 * <p>Run by the {@code generateModels} task: {@code ModelGenerator <swagger> <outputDir> <package>}.
 */
public final class ModelGenerator {

    /** The bulk bodies, and the field of each section entry that holds its items or rows. */
    private static final Map<String, String> ROOTS = Map.of(
            "BulkUpsertInput", "items",
            "BulkUpsertOutput", "rows",
            "BulkQueryOutput", "items");

    /** Java names for properties that are not valid identifiers. */
    private static final Map<String, String> RENAMED = Map.of("class", "accountClass");

    private static final Set<String> KEYWORDS = Set.of("abstract", "assert", "boolean", "break", "byte", "case",
            "catch", "char", "class", "const", "continue", "default", "do", "double", "else", "enum", "extends",
            "final", "finally", "float", "for", "goto", "if", "implements", "import", "instanceof", "int",
            "interface", "long", "native", "new", "package", "private", "protected", "public", "return", "short",
            "static", "strictfp", "super", "switch", "synchronized", "this", "throw", "throws", "transient", "try",
            "void", "volatile", "while", "null", "true", "false");

    /** Names a getter cannot take: they would override or overload a method of {@code Object}. */
    private static final Set<String> RESERVED = Set.of("hashCode", "toString", "getClass", "notify", "notifyAll",
            "wait", "clone", "finalize", "equals");

    private final JsonNode schemas;
    private final String packageName;
    private final Map<String, JsonNode> models = new TreeMap<>();

    private ModelGenerator(JsonNode schemas, String packageName) {
        this.schemas = schemas;
        this.packageName = packageName;
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 3) {
            throw new IllegalArgumentException("usage: ModelGenerator <swagger> <outputDir> <package>");
        }
        // The document is larger than the parser's default limit.
        var loader = new LoaderOptions();
        loader.setCodePointLimit(64 * 1024 * 1024);
        var yaml = new ObjectMapper(YAMLFactory.builder().loaderOptions(loader).build());
        var schemas = yaml.readTree(Path.of(args[0]).toFile()).at("/components/schemas");
        if (!schemas.isObject()) {
            throw new IllegalArgumentException(args[0] + " has no components.schemas");
        }

        var generator = new ModelGenerator(schemas, args[2]);
        generator.collect();
        clear(Path.of(args[1]));
        var dir = Path.of(args[1]).resolve(args[2].replace('.', '/'));
        Files.createDirectories(dir);
        for (var model : generator.models.entrySet()) {
            Files.writeString(dir.resolve(model.getKey() + ".java"),
                    generator.source(model.getKey(), model.getValue()), StandardCharsets.UTF_8);
        }
        var apiPackage = args[2].substring(0, args[2].lastIndexOf('.'));
        var apiDir = Path.of(args[1]).resolve(apiPackage.replace('.', '/'));
        Files.createDirectories(apiDir);
        var methods = new SectionMethods(generator, apiPackage, args[2]);
        for (var file : methods.sources().entrySet()) {
            var target = file.getKey().startsWith("model/") ? dir.resolve(file.getKey().substring(6))
                    : apiDir.resolve(file.getKey());
            Files.writeString(target, file.getValue(), StandardCharsets.UTF_8);
        }
        System.out.println("Generated " + generator.models.size() + " model types in " + dir);
    }

    /** Deletes what an earlier run left, so a schema that is gone leaves no type behind. */
    private static void clear(Path outputDir) throws IOException {
        if (!Files.exists(outputDir)) {
            return;
        }
        try (var paths = Files.walk(outputDir)) {
            for (var path : paths.sorted(Comparator.reverseOrder()).toList()) {
                if (!path.equals(outputDir)) {
                    Files.delete(path);
                }
            }
        }
    }

    // ── Which schemas ──

    /** Collects the item and row schemas of every section, and the schemas they refer to. */
    private void collect() {
        ROOTS.forEach((root, itemsField) -> {
            for (var module : schema(root).path("properties")) {
                for (var section : resolve(module).path("properties")) {
                    var entry = resolve(section.has("items") ? section.get("items") : section);
                    var items = entry.path("properties").path(itemsField).path("items");
                    if (items.has("$ref")) {
                        collect(items);
                    }
                }
            }
        });
    }

    /** Collects every object schema reachable from {@code node}. */
    private void collect(JsonNode node) {
        if (node.has("$ref")) {
            var name = refName(node);
            var target = schema(name);
            requireSupported(name, target);
            if (target.has("properties")) {
                if (models.putIfAbsent(name, target) == null) {
                    target.get("properties").forEach(this::collect);
                }
            } else if (target.has("items") || target.has("additionalProperties")) {
                throw new IllegalStateException("schema " + name + " is a named array or map: not supported");
            }
            return;
        }
        requireSupported("a property", node);
        if (node.has("properties")) {
            throw new IllegalStateException("an inline object schema has no name to generate a type from: " + node);
        }
        if (node.has("items")) {
            collect(node.get("items"));
        }
        if (node.path("additionalProperties").isObject()) {
            collect(node.get("additionalProperties"));
        }
    }

    private static void requireSupported(String what, JsonNode schema) {
        for (var composite : List.of("allOf", "oneOf", "anyOf")) {
            if (schema.has(composite)) {
                throw new IllegalStateException(what + " uses " + composite + ": not supported");
            }
        }
    }

    JsonNode schema(String name) {
        var schema = schemas.get(name);
        if (schema == null) {
            throw new IllegalStateException("no schema named " + name);
        }
        return schema;
    }

    JsonNode resolve(JsonNode node) {
        return node.has("$ref") ? schema(refName(node)) : node;
    }

    static String refName(JsonNode node) {
        var ref = node.get("$ref").asText();
        return ref.substring(ref.lastIndexOf('/') + 1);
    }

    // ── Types ──

    /** The Java type of a property, adding what it needs to {@code imports}. */
    private String javaType(JsonNode node, Set<String> imports) {
        if (node.has("$ref")) {
            var name = refName(node);
            return models.containsKey(name) ? name : javaType(schema(name), imports);
        }
        var type = node.path("type").asText("");
        switch (type) {
            case "string":
                return "String";
            case "boolean":
                return "Boolean";
            case "integer":
                return "int64".equals(node.path("format").asText()) ? "Long" : "Integer";
            case "number":
                return "Double";
            case "array":
                imports.add("java.util.List");
                return "List<" + javaType(node.path("items"), imports) + ">";
            case "object":
                imports.add("java.util.Map");
                var values = node.path("additionalProperties");
                return "Map<String, " + (values.isObject() && !values.isEmpty() ? javaType(values, imports) : "Object")
                        + ">";
            default:
                return "Object";
        }
    }

    private static String javaName(String property) {
        var renamed = RENAMED.get(property);
        if (renamed != null) {
            return renamed;
        }
        var name = new StringBuilder();
        for (var i = 0; i < property.length(); i++) {
            var c = property.charAt(i);
            name.append(i == 0 ? (Character.isJavaIdentifierStart(c) ? c : '_')
                    : (Character.isJavaIdentifierPart(c) ? c : '_'));
        }
        return KEYWORDS.contains(name.toString()) || RESERVED.contains(name.toString()) ? name + "_" : name.toString();
    }

    // ── Source ──

    private static final class Field {
        String property;
        String name;
        String type;
        String doc;
    }

    private String source(String className, JsonNode schema) {
        var imports = new TreeSet<String>();
        imports.add("com.fasterxml.jackson.annotation.JsonAutoDetect");
        imports.add("com.fasterxml.jackson.annotation.JsonInclude");
        imports.add("java.util.Objects");

        var required = new TreeSet<String>();
        schema.path("required").forEach(name -> required.add(name.asText()));

        var fields = new ArrayList<Field>();
        var properties = new TreeMap<String, JsonNode>();
        schema.get("properties").fields().forEachRemaining(e -> properties.put(e.getKey(), e.getValue()));
        // Required fields first, then the rest, each in name order.
        var ordered = new ArrayList<String>(required);
        properties.keySet().stream().filter(name -> !required.contains(name)).forEach(ordered::add);
        for (var property : ordered) {
            var node = properties.get(property);
            if (node == null) {
                continue;
            }
            var field = new Field();
            field.property = property;
            field.name = javaName(property);
            field.type = javaType(node, imports);
            field.doc = doc(node, required.contains(property));
            if (!field.name.equals(property)) {
                imports.add("com.fasterxml.jackson.annotation.JsonProperty");
            }
            fields.add(field);
        }

        var s = new StringBuilder();
        s.append("// Copyright © 2026 Kaleido, Inc.\n//\n// SPDX-License-Identifier: Apache-2.0\n//\n");
        s.append("// Generated from swagger/subledger.yaml by ModelGenerator. Do not edit.\n\n");
        s.append("package ").append(packageName).append(";\n\n");
        String group = null;
        for (var name : imports) {
            var top = name.substring(0, name.indexOf('.'));
            if (group != null && !group.equals(top)) {
                s.append('\n');
            }
            group = top;
            s.append("import ").append(name).append(";\n");
        }
        s.append("\n/**\n * The {@code ").append(className).append("} schema of the Subledger API");
        s.append(className.endsWith("Input") ? ", as it is written" : "").append(".\n");
        s.append(" * Each field has a getter and a fluent setter of its name; fields left unset are not sent.\n */\n");
        s.append("@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY,\n");
        s.append("        getterVisibility = JsonAutoDetect.Visibility.NONE,\n");
        s.append("        isGetterVisibility = JsonAutoDetect.Visibility.NONE,\n");
        s.append("        setterVisibility = JsonAutoDetect.Visibility.NONE)\n");
        s.append("@JsonInclude(JsonInclude.Include.NON_NULL)\n");
        s.append("public final class ").append(className).append(" {\n\n");

        for (var f : fields) {
            if (!f.name.equals(f.property)) {
                s.append("    @JsonProperty(\"").append(f.property).append("\")\n");
            }
            s.append("    private ").append(f.type).append(' ').append(f.name).append(";\n");
        }
        for (var f : fields) {
            s.append('\n').append(f.doc);
            s.append("    public ").append(f.type).append(' ').append(f.name).append("() {\n");
            s.append("        return ").append(f.name).append(";\n    }\n");
            s.append('\n').append(f.doc);
            s.append("    public ").append(className).append(' ').append(f.name).append('(').append(f.type).append(' ')
                    .append(f.name).append(") {\n");
            s.append("        this.").append(f.name).append(" = ").append(f.name).append(";\n");
            s.append("        return this;\n    }\n");
        }

        s.append("\n    @Override\n    public boolean equals(Object o) {\n");
        s.append("        if (this == o) {\n            return true;\n        }\n");
        s.append("        if (!(o instanceof ").append(className).append(")) {\n            return false;\n        }\n");
        if (fields.isEmpty()) {
            s.append("        return true;\n");
        } else {
            s.append("        var that = (").append(className).append(") o;\n        return ");
            for (var i = 0; i < fields.size(); i++) {
                var name = fields.get(i).name;
                s.append(i == 0 ? "" : "\n                && ").append("Objects.equals(this.").append(name)
                        .append(", that.").append(name).append(')');
            }
            s.append(";\n");
        }
        s.append("    }\n\n    @Override\n    public int hashCode() {\n        return Objects.hash(");
        s.append(wrapped(fields.stream().map(f -> "this." + f.name).toList(), "                ")).append(");\n    }\n");

        s.append("\n    /** The fields that are set. */\n    @Override\n    public String toString() {\n");
        s.append("        var text = new StringBuilder(\"").append(className).append("{\");\n");
        for (var f : fields) {
            s.append("        if (this.").append(f.name).append(" != null) {\n");
            s.append("            text.append(text.charAt(text.length() - 1) == '{' ? \"\" : \", \").append(\"")
                    .append(f.property).append("=\").append(this.").append(f.name).append(");\n        }\n");
        }
        s.append("        return text.append('}').toString();\n    }\n}\n");
        return s.toString();
    }

    private static String wrapped(List<String> names, String indent) {
        var s = new StringBuilder();
        var line = 0;
        for (var i = 0; i < names.size(); i++) {
            var part = names.get(i) + (i < names.size() - 1 ? ", " : "");
            if (line + part.length() > 80) {
                s.append('\n').append(indent);
                line = 0;
            }
            s.append(part);
            line += part.length();
        }
        return s.toString();
    }

    /** A Javadoc comment from a property's description, its enum values and whether it is required. */
    private String doc(JsonNode node, boolean required) {
        var described = node.has("description") ? node : node.has("$ref") ? schema(refName(node)) : node;
        var text = described.path("description").asText("").strip();
        // A description inherited from a shared schema describes another field's use of it.
        if (node.has("$ref") && !node.has("description")) {
            text = "";
        }
        var enumerated = node.has("enum") ? node : node.path("items");
        var lines = new ArrayList<String>();
        if (!text.isEmpty()) {
            lines.addAll(wrapText(escape(text) + (text.endsWith(".") ? "" : "."), 100));
        }
        if (enumerated.has("enum")) {
            var values = new ArrayList<String>();
            enumerated.get("enum").forEach(v -> values.add("<code>" + escape(v.asText()) + "</code>"));
            lines.addAll(wrapText("One of " + String.join(", ", values) + ".", 100));
        }
        if (required) {
            lines.add("Required.");
        }
        if (lines.isEmpty()) {
            return "";
        }
        if (lines.size() == 1) {
            return "    /** " + lines.get(0) + " */\n";
        }
        var s = new StringBuilder("    /**\n");
        lines.forEach(line -> s.append("     * ").append(line).append('\n'));
        return s.append("     */\n").toString();
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("*/", "*&#47;")
                .replace("@", "{@literal @}").replace("\\", "&#92;").replaceAll("\\s+", " ");
    }

    private static List<String> wrapText(String text, int width) {
        var lines = new ArrayList<String>();
        var line = new StringBuilder();
        for (var word : text.split(" ")) {
            if (line.length() > 0 && line.length() + 1 + word.length() > width) {
                lines.add(line.toString());
                line.setLength(0);
            }
            line.append(line.length() > 0 ? " " : "").append(word);
        }
        if (line.length() > 0) {
            lines.add(line.toString());
        }
        return lines;
    }
}
