// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
//     http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.

package io.kaleido.sdk.subledger;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.LoaderOptions;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** Checks {@link Section} against the OpenAPI document the model types are generated from. */
class SectionSwaggerTest {

    private static JsonNode schemas;

    @BeforeAll
    static void readSwagger() throws IOException {
        var loader = new LoaderOptions();
        loader.setCodePointLimit(64 * 1024 * 1024);
        var yaml = new ObjectMapper(YAMLFactory.builder().loaderOptions(loader).build());
        schemas = yaml.readTree(Path.of("swagger/subledger.yaml").toFile()).at("/components/schemas");
    }

    private static JsonNode resolve(JsonNode node) {
        if (!node.has("$ref")) {
            return node;
        }
        var ref = node.get("$ref").asText();
        return schemas.get(ref.substring(ref.lastIndexOf('/') + 1));
    }

    private static String refName(JsonNode node) {
        var ref = node.path("$ref").asText();
        return ref.substring(ref.lastIndexOf('/') + 1);
    }

    /** Each section of a bulk body, as {@code path -> "scoped|unscoped <type of its items>"}. */
    private static Map<String, String> sections(String body, String itemsField) {
        var sections = new TreeMap<String, String>();
        schemas.get(body).get("properties").fields().forEachRemaining(module -> {
            if (module.getKey().equals("options")) {
                return;
            }
            resolve(module.getValue()).get("properties").fields().forEachRemaining(section -> {
                var scoped = section.getValue().has("items");
                var entry = resolve(scoped ? section.getValue().get("items") : section.getValue());
                var type = itemsField == null ? "" : " " + refName(entry.at("/properties/" + itemsField + "/items"));
                sections.put(module.getKey() + "." + section.getKey(), (scoped ? "scoped" : "unscoped") + type);
            });
        });
        return sections;
    }

    private static String scope(Section<?, ?> section) {
        return section.scoped() ? "scoped" : "unscoped";
    }

    @Test
    void theWritableSectionsAreThoseOfABulkUpsertWithTheirItemTypes() {
        var writable = Section.values().stream().filter(Section::writable).collect(Collectors.toMap(
                Section::path, s -> scope(s) + " " + s.inputType().getSimpleName(), (a, b) -> a, TreeMap::new));

        assertEquals(sections("BulkUpsertInput", "items"), writable);
    }

    @Test
    void everySectionCanBeQueriedAndReturnsItsRowType() {
        var all = Section.values().stream().collect(Collectors.toMap(
                Section::path, s -> scope(s) + " " + s.outputType().getSimpleName(), (a, b) -> a, TreeMap::new));

        assertEquals(sections("BulkQueryOutput", "items"), all);
        assertEquals(sections("BulkQueryInput", null).keySet(), all.keySet());
    }

    @Test
    void aBulkUpsertReturnsTheSameRowTypes() {
        var writable = Section.values().stream().filter(Section::writable).collect(Collectors.toMap(
                Section::path, s -> scope(s) + " " + s.outputType().getSimpleName(), (a, b) -> a, TreeMap::new));

        assertEquals(sections("BulkUpsertOutput", "rows"), writable);
    }

    @Test
    void scopedSectionsAreRootedByTheirModulesField() {
        schemas.get("BulkUpsertInput").get("properties").fields().forEachRemaining(module ->
                resolve(module.getValue()).get("properties").fields().forEachRemaining(section -> {
                    if (section.getValue().has("items")) {
                        var rootField = BulkModule.valueOf(module.getKey().toUpperCase()).rootField();
                        assertTrue(section.getValue().at("/items/properties").has(rootField),
                                module.getKey() + "." + section.getKey());
                    }
                }));
    }

    @Test
    void identityFieldsAreFieldsOfTheItem() {
        for (var section : Section.values()) {
            if (!section.writable()) {
                assertEquals(Void.class, section.inputType(), section.path());
                continue;
            }
            var properties = schemas.get(section.inputType().getSimpleName()).get("properties");
            for (var field : section.identity()) {
                assertTrue(properties.has(field), section.path() + " has no " + field);
            }
        }
    }
}
