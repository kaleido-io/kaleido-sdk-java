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

package io.kaleido.sdk.subledger.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.databind.JsonNode;
import io.kaleido.sdk.core.JSON;
import io.kaleido.sdk.subledger.ReturnOptions;
import io.kaleido.sdk.subledger.Section;

import java.util.ArrayList;
import java.util.List;

/**
 * What a bulk upsert did. Each section entry sent has an entry here, which reports only what
 * its {@link ReturnOptions} asked for.
 *
 * <pre>{@code
 * List<Transaction> transactions = result.lifecycleTransactions();
 * }</pre>
 */
public final class BulkUpsertResult implements SectionRows {

    private final JsonNode json;

    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public BulkUpsertResult(JsonNode json) {
        this.json = json;
    }

    /** The entries of a section, empty when the upsert did not include it. */
    public <O> List<Entry<O>> entries(Section<?, O> section) {
        return entries(section, section.outputType());
    }

    /**
     * The entries of a section, with their rows read as a type of your own, a {@code Map} or a
     * {@code JsonNode}.
     */
    public <T> List<Entry<T>> entries(Section<?, ?> section, Class<T> type) {
        var entries = new ArrayList<Entry<T>>();
        for (var entry : entries(json, section)) {
            var created = entry.has("created") ? entry.path("created") : entry.path("inserted");
            entries.add(new Entry<>(text(entry, section.module().rootField()), strings(created),
                    strings(entry.path("updated")), strings(entry.path("ignored")),
                    convert(entry.path("rows"), type)));
        }
        return List.copyOf(entries);
    }

    /** The rows of every entry of a section; empty unless rows were asked for. */
    @Override
    public <O> List<O> rows(Section<?, O> section) {
        return rows(section, section.outputType());
    }

    /** The rows of every entry of a section, read as a type of your own, a {@code Map} or a {@code JsonNode}. */
    public <T> List<T> rows(Section<?, ?> section, Class<T> type) {
        var rows = new ArrayList<T>();
        entries(section, type).forEach(entry -> rows.addAll(entry.rows()));
        return List.copyOf(rows);
    }

    /** The response, as it was received. */
    @JsonValue
    public JsonNode json() {
        return json;
    }

    @Override
    public String toString() {
        return "BulkUpsertResult" + json;
    }

    /**
     * What the upsert did in one section, under one root.
     *
     * @param root    the book, chain, token or transaction type written under, as the service
     *                names it; null for a section that is not under a root
     * @param created the URNs created (for an identifier, its value), when status was asked for
     * @param updated the URNs updated, when status was asked for
     * @param ignored the URNs left as they were, when status was asked for
     * @param rows    the rows written or replayed, when rows were asked for
     * @param <T>     the row type
     */
    public record Entry<T>(String root, List<String> created, List<String> updated, List<String> ignored,
                           List<T> rows) {
    }

    // ── Shared with BulkQueryResult ──

    /** A section's entries: the elements of a scoped section, or the one entry of the others. */
    static List<JsonNode> entries(JsonNode json, Section<?, ?> section) {
        var value = json == null ? null : json.path(section.module().key()).get(section.key());
        if (value == null || value.isNull()) {
            return List.of();
        }
        var list = new ArrayList<JsonNode>();
        if (value.isArray()) {
            value.forEach(list::add);
        } else {
            list.add(value);
        }
        return list;
    }

    static String text(JsonNode node, String field) {
        return field != null && node.hasNonNull(field) ? node.get(field).asText() : null;
    }

    private static List<String> strings(JsonNode array) {
        var list = new ArrayList<String>();
        array.forEach(item -> list.add(item.asText()));
        return List.copyOf(list);
    }

    static <T> List<T> convert(JsonNode array, Class<T> type) {
        var items = new ArrayList<T>();
        array.forEach(node -> items.add(JSON.MAPPER.convertValue(node, type)));
        return List.copyOf(items);
    }
}
