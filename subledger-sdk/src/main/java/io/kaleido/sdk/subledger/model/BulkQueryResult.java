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
import io.kaleido.sdk.subledger.Section;

import java.util.ArrayList;
import java.util.List;

/**
 * What a bulk query matched. Each query has a page of results: one for a section that is not
 * under a root, and one per query, in the order asked, for a section that is.
 *
 * <pre>{@code
 * List<JournalEntry> entries = result.accountingJournalEntries();
 * for (var page : result.pages(Section.ACCOUNTING_POSITIONS)) {
 *     log.info("{}: {} positions", page.root(), page.count());
 * }
 * }</pre>
 */
public final class BulkQueryResult implements SectionItems {

    private final JsonNode json;

    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public BulkQueryResult(JsonNode json) {
        this.json = json;
    }

    /** The pages of a section, empty when the query did not include it. */
    public <O> List<Page<O>> pages(Section<?, O> section) {
        return pages(section, section.outputType());
    }

    /**
     * The pages of a section, with their items read as a type of your own, a {@code Map} or a
     * {@code JsonNode}.
     */
    public <T> List<Page<T>> pages(Section<?, ?> section, Class<T> type) {
        var pages = new ArrayList<Page<T>>();
        for (var entry : BulkUpsertResult.entries(json, section)) {
            pages.add(new Page<>(BulkUpsertResult.text(entry, section.module().rootField()),
                    entry.path("count").isNumber() ? entry.path("count").asLong() : null,
                    entry.path("allItems").isBoolean() ? entry.path("allItems").asBoolean() : null,
                    BulkUpsertResult.convert(entry.path("items"), type)));
        }
        return List.copyOf(pages);
    }

    /** The items of every page of a section. */
    @Override
    public <O> List<O> items(Section<?, O> section) {
        return items(section, section.outputType());
    }

    /** The items of every page of a section, read as a type of your own, a {@code Map} or a {@code JsonNode}. */
    public <T> List<T> items(Section<?, ?> section, Class<T> type) {
        var items = new ArrayList<T>();
        pages(section, type).forEach(page -> items.addAll(page.items()));
        return List.copyOf(items);
    }

    /** The response, as it was received. */
    @JsonValue
    public JsonNode json() {
        return json;
    }

    @Override
    public String toString() {
        return "BulkQueryResult" + json;
    }

    /**
     * The results of one query.
     *
     * @param root     the book, chain, token or transaction type queried, as the service names it;
     *                 null for a section that is not under a root
     * @param count    how many items the page holds; the service does not count the matches beyond it
     * @param allItems true when the page holds every matching item, false when a limit cut it short
     * @param items    the items
     * @param <T>      the item type
     */
    public record Page<T>(String root, Long count, Boolean allItems, List<T> items) {
    }
}
