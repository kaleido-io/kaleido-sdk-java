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

import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.kaleido.sdk.core.JSON;

import java.util.ArrayList;
import java.util.List;

/**
 * The body of one bulk upsert, as is: any mix of sections, written in one request. Each row may
 * be named only once; {@link BulkUpsertBuilder} combines repeats for you.
 *
 * <pre>{@code
 * var settings = SectionSettings.of(UpdateStrategy.CREATE_ONLY, LabelStrategy.CREATE_OR_IGNORE);
 * subledger.bulkUpsert(new BulkUpsert()
 *         .addRegistryAssets(settings, List.of(new AssetInput().name("USD").decimals(2)))
 *         .addLifecycleTransactions("td-transfer", settings.withOptions(ReturnOptions.ROWS),
 *                 List.of(new TransactionInput().name("tx1").labels(Map.of("uetr", "demo-uetr-tx1")))));
 * }</pre>
 *
 * <p>There is an {@code add} method for each section; the {@code add} methods that take a
 * {@link Section} do the same for a section chosen at run time.
 */
public final class BulkUpsert implements SectionEntries<BulkUpsert> {

    private final ObjectNode body = JSON.MAPPER.createObjectNode();
    private int size;

    /** Adds an entry for a section that is not written under a root, such as assets or books. */
    public <I> BulkUpsert add(Section<I, ?> section, SectionSettings settings, List<? extends I> items) {
        return add(section, null, settings, items);
    }

    /**
     * Adds an entry for a section written under a root.
     *
     * @param root the book, chain, token or transaction type, as a ref or a full URN; refs inside
     *             the items are read relative to it
     */
    @Override
    public <I> BulkUpsert add(Section<I, ?> section, String root, SectionSettings settings, List<? extends I> items) {
        return addRaw(section, root, settings, items);
    }

    /**
     * Adds an entry whose items are not of the section's type: a {@code Map}, a {@code JsonNode}
     * or a type of your own that serializes to a JSON object. Use it to send a field the
     * section's type does not have yet.
     *
     * @param root the root of a scoped section, as a ref or a full URN; null for the others
     */
    public BulkUpsert addRaw(Section<?, ?> section, String root, SectionSettings settings, List<?> items) {
        section.checkWritable();
        section.checkRoot(root);
        if (settings == null || settings.updateStrategy() == null) {
            throw new IllegalArgumentException(section.path() + " needs an updateStrategy");
        }
        var converted = toItems(section, items);
        var module = body.withObject(section.module().key());
        if (!section.scoped() && module.has(section.key())) {
            throw new IllegalArgumentException(section.path() + " takes a single entry, and already has one");
        }
        ObjectNode entry = section.scoped() ? module.withArray(section.key()).addObject()
                : module.putObject(section.key());
        if (section.scoped()) {
            entry.put(section.module().rootField(), root);
        }
        entry.setAll((ObjectNode) JSON.MAPPER.valueToTree(settings));
        var list = entry.putArray("items");
        list.addAll(converted);
        size += converted.size();
        return this;
    }

    /** The items as JSON objects of their own, checked before anything is changed. */
    static List<ObjectNode> toItems(Section<?, ?> section, List<?> items) {
        var converted = new ArrayList<ObjectNode>();
        for (var item : items) {
            if (item == null) {
                throw new IllegalArgumentException("an item of " + section.path() + " is null");
            }
            if (!(Models.tree(item) instanceof ObjectNode object)) {
                throw new IllegalArgumentException("an item of " + section.path() + " is not a JSON object: "
                        + item.getClass().getSimpleName());
            }
            converted.add(object.deepCopy());
        }
        return converted;
    }

    /** How many items this upsert holds. */
    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    /** The body, as it is sent. */
    @JsonValue
    public ObjectNode json() {
        return body.deepCopy();
    }

    @Override
    public String toString() {
        return "BulkUpsert" + body;
    }
}
