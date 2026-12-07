// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package io.kaleido.sdk.subledger.codegen;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Generates the interfaces that give the bulk types a method for each section, such as
 * {@code addRegistryAsset} and {@code queryAccountingJournalEntries}. Each method calls the
 * type's own method that takes a {@code Section}.
 */
final class SectionMethods {

    /** The fields that name the root of a scoped section; an entry has exactly one. */
    private static final Set<String> ROOT_FIELDS = Set.of("bookUrn", "chainUrn", "tokenUrn", "transactionTypeUrn");

    /** A section of a bulk body. */
    private static final class Sec {
        String module;
        String key;
        String rootField;
        String inputType;
        String outputType;

        /** {@code RegistryAssets}. */
        String plural() {
            return upperFirst(module) + upperFirst(key);
        }

        /** {@code RegistryAsset}. */
        String singular() {
            var plural = plural();
            if (plural.endsWith("ies")) {
                return plural.substring(0, plural.length() - 3) + "y";
            }
            if (plural.matches(".*(ss|sh|ch|x|z)es")) {
                return plural.substring(0, plural.length() - 2);
            }
            if (!plural.endsWith("s") || plural.endsWith("ss")) {
                throw new IllegalStateException("no singular known for section " + path());
            }
            return plural.substring(0, plural.length() - 1);
        }

        /** {@code REGISTRY_ASSETS}. */
        String constant() {
            return "Section." + module.toUpperCase(Locale.ROOT) + "_"
                    + key.replaceAll("([a-z])([A-Z])", "$1_$2").toUpperCase(Locale.ROOT);
        }

        /** {@code registry.assets}. */
        String path() {
            return module + "." + key;
        }

        String rootNoun() {
            return rootField == null ? null
                    : rootField.substring(0, rootField.length() - 3).replaceAll("([a-z])([A-Z])", "$1 $2")
                            .toLowerCase(Locale.ROOT);
        }
    }

    private final ModelGenerator models;
    private final String apiPackage;
    private final String modelPackage;
    private final Map<String, Sec> sections = new LinkedHashMap<>();

    SectionMethods(ModelGenerator models, String apiPackage, String modelPackage) {
        this.models = models;
        this.apiPackage = apiPackage;
        this.modelPackage = modelPackage;
        read("BulkQueryOutput", "items", false);
        read("BulkUpsertInput", "items", true);
    }

    private void read(String body, String itemsField, boolean input) {
        var modules = new TreeMap<String, JsonNode>();
        models.schema(body).get("properties").fields().forEachRemaining(e -> modules.put(e.getKey(), e.getValue()));
        modules.forEach((module, moduleNode) -> {
            var keys = new TreeMap<String, JsonNode>();
            models.resolve(moduleNode).get("properties").fields().forEachRemaining(e -> keys.put(e.getKey(), e.getValue()));
            keys.forEach((key, node) -> {
                var entry = models.resolve(node.has("items") ? node.get("items") : node);
                var sec = sections.computeIfAbsent(module + "." + key, k -> new Sec());
                sec.module = module;
                sec.key = key;
                var type = ModelGenerator.refName(entry.at("/properties/" + itemsField + "/items"));
                if (input) {
                    sec.inputType = type;
                } else {
                    sec.outputType = type;
                }
                if (node.has("items")) {
                    var roots = new ArrayList<String>();
                    entry.get("properties").fieldNames().forEachRemaining(name -> {
                        if (ROOT_FIELDS.contains(name)) {
                            roots.add(name);
                        }
                    });
                    if (roots.size() != 1) {
                        throw new IllegalStateException("section " + sec.path() + " should have one root field of "
                                + ROOT_FIELDS + ", and has " + roots);
                    }
                    sec.rootField = roots.get(0);
                }
            });
        });
    }

    /** The sources by file name; those under {@code model/} belong to the model package. */
    Map<String, String> sources() {
        var sources = new TreeMap<String, String>();
        sources.put("SectionAdders.java", adders());
        sources.put("SectionEntries.java", entries());
        sources.put("SectionQueries.java", queries());
        sources.put("model/SectionRows.java", results("SectionRows", "rows",
                "The rows a bulk upsert returned, by section; empty unless the section asked for rows."));
        sources.put("model/SectionItems.java", results("SectionItems", "items",
                "The items a bulk query matched, by section; those of every page of the section together."));
        return sources;
    }

    private String header(String pkg, Set<String> imports) {
        var s = new StringBuilder();
        s.append("// Copyright © 2026 Kaleido, Inc.\n//\n// SPDX-License-Identifier: Apache-2.0\n//\n");
        s.append("// Generated from swagger/subledger.yaml by ModelGenerator. Do not edit.\n\n");
        s.append("package ").append(pkg).append(";\n\n");
        String group = null;
        for (var name : imports) {
            var top = name.substring(0, name.indexOf('.'));
            if (group != null && !group.equals(top)) {
                s.append('\n');
            }
            group = top;
            s.append("import ").append(name).append(";\n");
        }
        return s.append('\n').toString();
    }

    private List<Sec> writable() {
        var list = new ArrayList<Sec>();
        sections.values().stream().filter(sec -> sec.inputType != null).forEach(list::add);
        return list;
    }

    private Set<String> inputImports() {
        var imports = new TreeSet<String>();
        writable().forEach(sec -> imports.add(modelPackage + "." + sec.inputType));
        imports.add("java.util.List");
        return imports;
    }

    /** For the builder and its auto-flush wrapper: one item at a time. */
    private String adders() {
        var s = new StringBuilder(header(apiPackage, inputImports()));
        s.append("/**\n * A method for each section a bulk upsert can write, to add one item to it.\n *\n");
        s.append(" * @param <T> the type the methods return, for chaining\n */\n");
        s.append("public interface SectionAdders<T> {\n\n");
        s.append("    /**\n     * Adds items to a section.\n     *\n");
        s.append("     * @param root           the root of a scoped section, as a ref or a full URN; null for the others\n");
        s.append("     * @param updateStrategy the update strategy of these items, for a scoped section; null for the\n");
        s.append("     *                       section's own\n");
        s.append("     * @param duplicates     what to do with an item for a row already held\n     */\n");
        s.append("    <I> T add(Section<I, ?> section, String root, List<? extends I> items, UpdateStrategy updateStrategy,\n");
        s.append("            DuplicateStrategy duplicates);\n");
        for (var sec : writable()) {
            var root = sec.rootField;
            var params = (root != null ? "String " + root + ", " : "") + sec.inputType + " item";
            var under = root != null ? " under a " + sec.rootNoun() : "";
            s.append("\n    /** Adds an item to {@code ").append(sec.path()).append('}').append(under)
                    .append(", merging it into one already held for the same row. */\n");
            s.append("    default T add").append(sec.singular()).append('(').append(params).append(") {\n");
            s.append("        return add(").append(sec.constant()).append(", ").append(root != null ? root : "null")
                    .append(", List.of(item), null, DuplicateStrategy.MERGE);\n    }\n");
            s.append("\n    /** Adds an item to {@code ").append(sec.path()).append('}').append(under).append(". */\n");
            s.append("    default T add").append(sec.singular()).append('(').append(params)
                    .append(", DuplicateStrategy duplicates) {\n");
            s.append("        return add(").append(sec.constant()).append(", ").append(root != null ? root : "null")
                    .append(", List.of(item), null, duplicates);\n    }\n");
            if (root == null) {
                continue;
            }
            var strategyDoc = "\n    /**\n     * Adds an item to {@code " + sec.path() + "}" + under + ", written with its own update\n"
                    + "     * strategy; items added without one keep the section's.\n     *\n"
                    + "     * @throws IllegalArgumentException when the row is already held with another strategy\n"
                    + "     */\n";
            s.append(strategyDoc);
            s.append("    default T add").append(sec.singular()).append('(').append(params)
                    .append(", UpdateStrategy updateStrategy) {\n");
            s.append("        return add(").append(sec.constant()).append(", ").append(root)
                    .append(", List.of(item), updateStrategy, DuplicateStrategy.MERGE);\n    }\n");
            s.append(strategyDoc);
            s.append("    default T add").append(sec.singular()).append('(').append(params)
                    .append(", UpdateStrategy updateStrategy,\n            DuplicateStrategy duplicates) {\n");
            s.append("        return add(").append(sec.constant()).append(", ").append(root)
                    .append(", List.of(item), updateStrategy, duplicates);\n    }\n");
        }
        return s.append("}\n").toString();
    }

    /** For the raw body: one entry, with its settings and items. */
    private String entries() {
        var s = new StringBuilder(header(apiPackage, inputImports()));
        s.append("/**\n * A method for each section a bulk upsert can write, to add an entry to it.\n *\n");
        s.append(" * @param <T> the type the methods return, for chaining\n */\n");
        s.append("public interface SectionEntries<T> {\n\n");
        s.append("    /**\n     * Adds an entry for a section.\n     *\n");
        s.append("     * @param root the root of a scoped section, as a ref or a full URN; null for the others\n     */\n");
        s.append("    <I> T add(Section<I, ?> section, String root, SectionSettings settings, List<? extends I> items);\n");
        for (var sec : writable()) {
            var root = sec.rootField;
            s.append("\n    /** Adds ").append(root != null ? "an entry for {@code " + sec.path() + "} under a " + sec.rootNoun()
                    : "the entry for {@code " + sec.path() + "}").append(". */\n");
            s.append("    default T add").append(sec.plural()).append('(').append(root != null ? "String " + root + ", " : "")
                    .append("SectionSettings settings,\n            List<").append(sec.inputType).append("> items) {\n");
            s.append("        return add(").append(sec.constant()).append(", ").append(root != null ? root : "null")
                    .append(", settings, items);\n    }\n");
        }
        return s.append("}\n").toString();
    }

    private String queries() {
        var s = new StringBuilder(header(apiPackage, new TreeSet<>()).stripTrailing()).append("\n\n");
        s.append("/**\n * A method for each section a bulk query can read.\n *\n");
        s.append(" * @param <T> the type the methods return, for chaining\n */\n");
        s.append("public interface SectionQueries<T> {\n\n");
        s.append("    /**\n     * Queries a section.\n     *\n");
        s.append("     * @param root the root of a scoped section, as a ref or a full URN; null for the others\n     */\n");
        s.append("    T query(Section<?, ?> section, String root, Query query);\n");
        for (var sec : sections.values()) {
            var root = sec.rootField;
            s.append("\n    /** Queries {@code ").append(sec.path()).append('}')
                    .append(root != null ? " under a " + sec.rootNoun() : "").append(". */\n");
            s.append("    default T query").append(sec.plural()).append('(').append(root != null ? "String " + root + ", " : "")
                    .append("Query query) {\n");
            s.append("        return query(").append(sec.constant()).append(", ").append(root != null ? root : "null")
                    .append(", query);\n    }\n");
        }
        return s.append("}\n").toString();
    }

    private String results(String name, String method, String doc) {
        var imports = new TreeSet<String>();
        imports.add(apiPackage + ".Section");
        imports.add("java.util.List");
        var s = new StringBuilder(header(modelPackage, imports));
        s.append("/** ").append(doc).append(" */\n");
        s.append("public interface ").append(name).append(" {\n\n");
        s.append("    /** The ").append(method).append(" of a section. */\n");
        s.append("    <O> List<O> ").append(method).append("(Section<?, O> section);\n");
        for (var sec : sections.values()) {
            if ("rows".equals(method) && sec.inputType == null) {
                continue;
            }
            s.append("\n    /** The ").append(method).append(" of {@code ").append(sec.path()).append("}. */\n");
            s.append("    default List<").append(sec.outputType).append("> ").append(lowerFirst(sec.plural())).append("() {\n");
            s.append("        return ").append(method).append('(').append(sec.constant()).append(");\n    }\n");
        }
        return s.append("}\n").toString();
    }

    private static String upperFirst(String s) {
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static String lowerFirst(String s) {
        return Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }
}
