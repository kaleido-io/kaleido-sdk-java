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
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.kaleido.sdk.core.JSON;
import io.kaleido.sdk.core.http.ServiceClientException;
import io.kaleido.sdk.subledger.model.BulkUpsertResult;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Collects subledger writes and sends them as one bulk upsert, naming each row at most once: an
 * item for a row the builder already holds is merged, skipped or replaced (see
 * {@link DuplicateStrategy}).
 *
 * <pre>{@code
 * var batch = subledger.newBulkUpsertBuilder(
 *         SectionSettings.of(UpdateStrategy.CREATE_ONLY, LabelStrategy.CREATE_OR_IGNORE));
 * batch.configure(Section.LIFECYCLE_TRANSACTIONS, SectionSettings.NONE.withOptions(ReturnOptions.ROWS));
 *
 * batch.addLifecycleTransaction("td-transfer", new TransactionInput().name("tx1"));
 * batch.addLifecycleLeg("td-transfer", new LegInput().transactionUrn("tx1").name("main")
 *         .assetUrn("USD").amount("100").fromUrn("alice").toUrn("bob"));
 *
 * Optional<BulkUpsertResult> result = batch.execute();
 * }</pre>
 *
 * <p>There is an {@code add} method for each section, such as {@code addRegistryAsset}; the
 * {@code add} methods that take a {@link Section} add several items at once.
 *
 * <p>A row is identified by its section, its root and the section's {@link Section#identity()
 * identity fields}. Refs are compared as written: a name and a full URN for the same parent are
 * not combined, and the service rejects the request with
 * {@link SubledgerErrors#DUPLICATE_URN} when both resolve to the same URN.
 *
 * <p>{@link #execute()} clears the items and finalizers, whether it succeeds or throws; the
 * defaults and {@link #configure} settings are kept, so the builder can be filled again. It is
 * not thread-safe.
 */
public final class BulkUpsertBuilder implements SectionAdders<BulkUpsertBuilder> {

    private record SectionKey(Section<?, ?> section, String root) {
    }

    /** An item, and the update strategy it was added with, if any. */
    private record Held(ObjectNode item, UpdateStrategy updateStrategy) {
    }

    private record EntryKey(SectionKey section, SectionSettings settings) {
    }

    private final SubledgerClient client;
    private final SectionSettings defaults;
    private final Map<Section<?, ?>, SectionSettings> configured = new HashMap<>();
    private final Map<SectionKey, Map<String, Held>> sections = new LinkedHashMap<>();
    private final List<Runnable> finalizers = new ArrayList<>();
    private int count;

    /**
     * @param defaults the settings of every section not overridden by {@link #configure}; needs
     *                 an {@code updateStrategy}
     */
    public BulkUpsertBuilder(SubledgerClient client, SectionSettings defaults) {
        if (defaults == null || defaults.updateStrategy() == null) {
            throw new IllegalArgumentException("the default settings need an updateStrategy");
        }
        this.client = client;
        this.defaults = defaults;
    }

    /** Adds items to a section that is not written under a root, merging repeats of a row. */
    public <I> BulkUpsertBuilder add(Section<I, ?> section, List<? extends I> items) {
        return add(section, null, items, DuplicateStrategy.MERGE);
    }

    /** Adds items to a section that is not written under a root. */
    public <I> BulkUpsertBuilder add(Section<I, ?> section, List<? extends I> items, DuplicateStrategy duplicates) {
        return add(section, null, items, duplicates);
    }

    /** Adds items to a section under a root, merging repeats of a row. */
    public <I> BulkUpsertBuilder add(Section<I, ?> section, String root, List<? extends I> items) {
        return add(section, root, items, DuplicateStrategy.MERGE);
    }

    /**
     * Adds items to a section under a root.
     *
     * @param root       the book, chain, token or transaction type, as a ref or a full URN
     * @param items      items of the section's type
     * @param duplicates what to do with an item for a row the builder already holds
     */
    public <I> BulkUpsertBuilder add(Section<I, ?> section, String root, List<? extends I> items,
            DuplicateStrategy duplicates) {
        return add(section, root, items, null, duplicates);
    }

    /**
     * Adds items to a section under a root, written with their own update strategy. They go in
     * an entry of their own in the same request, so items added without a strategy keep the
     * section's. Only a section under a root can take a second entry; for the others, set the
     * strategy with {@link #configure}.
     *
     * @param updateStrategy the update strategy of these items; null for the section's own
     * @throws IllegalArgumentException when a row is already held with another strategy, or the
     *                                  section is not under a root
     */
    @Override
    public <I> BulkUpsertBuilder add(Section<I, ?> section, String root, List<? extends I> items,
            UpdateStrategy updateStrategy, DuplicateStrategy duplicates) {
        return addRaw(section, root, items, updateStrategy, duplicates);
    }

    /**
     * Adds items that are not of the section's type: a {@code Map}, a {@code JsonNode} or a type
     * of your own that serializes to a JSON object. Use it to send a field the section's type
     * does not have yet.
     *
     * @param root           the root of a scoped section, as a ref or a full URN; null for the others
     * @param updateStrategy the update strategy of these items, for a scoped section; null for
     *                       the section's own
     */
    public BulkUpsertBuilder addRaw(Section<?, ?> section, String root, List<?> items,
            UpdateStrategy updateStrategy, DuplicateStrategy duplicates) {
        section.checkWritable();
        section.checkRoot(root);
        Objects.requireNonNull(duplicates, "duplicates");
        if (updateStrategy != null && !section.scoped()) {
            throw new IllegalArgumentException(section.path() + " has one updateStrategy for a request:"
                    + " set it with configure");
        }
        // Check everything before changing anything, so a failure leaves the builder as it was.
        var converted = BulkUpsert.toItems(section, items);
        var key = new SectionKey(section, root);
        var held = sections.getOrDefault(key, Map.of());
        var sectionStrategy = defaults.overriddenBy(configured.get(section)).updateStrategy();
        for (var item : converted) {
            // The last identity field names the row; those before it name an optional parent.
            var naming = section.identity().get(section.identity().size() - 1);
            if (!item.hasNonNull(naming)) {
                throw new IllegalArgumentException("an item of " + section.path() + " has no " + naming);
            }
            var existing = held.get(itemKey(section, item));
            if (existing != null && updateStrategy != null) {
                var current = existing.updateStrategy() != null ? existing.updateStrategy() : sectionStrategy;
                if (updateStrategy != current) {
                    throw new IllegalArgumentException("Conflicting updateStrategy for a row of " + section.path()
                            + ": " + itemKey(section, item));
                }
            }
        }

        var rows = sections.computeIfAbsent(key, k -> new LinkedHashMap<>());
        for (var item : converted) {
            var itemKey = itemKey(section, item);
            var existing = rows.get(itemKey);
            if (existing == null) {
                rows.put(itemKey, new Held(item, updateStrategy));
                count++;
                continue;
            }
            switch (duplicates) {
                case SKIP -> {
                }
                case REPLACE -> rows.put(itemKey, new Held(item, existing.updateStrategy()));
                case MERGE -> merge(existing.item(), item);
            }
        }
        return this;
    }

    /**
     * Overrides the default settings for a section, field by field: only the fields set in
     * {@code settings} change. A field keeps the first value it is given, so that two parts of a
     * program cannot quietly disagree about a section, and the settings outlast {@link #execute()};
     * {@link #clearConfiguration} forgets them.
     *
     * @throws IllegalArgumentException when a field was already configured to a different value
     */
    public BulkUpsertBuilder configure(Section<?, ?> section, SectionSettings settings) {
        section.checkWritable();
        Objects.requireNonNull(settings, "settings");
        var current = configured.getOrDefault(section, SectionSettings.NONE);
        conflict(section, "updateStrategy", current.updateStrategy(), settings.updateStrategy());
        conflict(section, "labelStrategy", current.labelStrategy(), settings.labelStrategy());
        conflict(section, "options", current.options(), settings.options());
        configured.put(section, current.overriddenBy(settings));
        return this;
    }

    /** Forgets what {@link #configure} set for a section, which goes back to the defaults. */
    public BulkUpsertBuilder clearConfiguration(Section<?, ?> section) {
        configured.remove(section);
        return this;
    }

    /** Forgets what {@link #configure} set for every section. */
    public BulkUpsertBuilder clearConfiguration() {
        configured.clear();
        return this;
    }

    private static void conflict(Section<?, ?> section, String field, Object current, Object update) {
        if (current != null && update != null && !current.equals(update)) {
            throw new IllegalArgumentException("Conflicting " + field + " for " + section.path());
        }
    }

    /**
     * Runs after the next successful {@link #execute()}, in the order added; not run when it
     * throws.
     */
    public BulkUpsertBuilder addFinalizer(Runnable finalizer) {
        finalizers.add(finalizer);
        return this;
    }

    /** A wrapper that sends the builder's items each time it holds {@code flushAt} of them. */
    public BulkUpsertAutoFlush autoFlush(int flushAt) {
        return new BulkUpsertAutoFlush(this, flushAt);
    }

    public boolean hasUpdates() {
        return count > 0;
    }

    /** How many rows the builder holds. */
    public int count() {
        return count;
    }

    /** The upsert {@link #execute()} would send. */
    public BulkUpsert toBulkUpsert() {
        // One entry for each root and each update strategy its items are written with.
        var entries = new LinkedHashMap<EntryKey, List<ObjectNode>>();
        sections.forEach((key, items) -> {
            var settings = defaults.overriddenBy(configured.get(key.section()));
            for (var held : items.values()) {
                var own = held.updateStrategy() == null ? settings : settings.withUpdateStrategy(held.updateStrategy());
                entries.computeIfAbsent(new EntryKey(key, own), k -> new ArrayList<>()).add(held.item());
            }
        });
        var upsert = new BulkUpsert();
        entries.forEach((key, items) -> upsert.addRaw(key.section().section(), key.section().root(),
                key.settings(), items));
        return upsert;
    }

    /**
     * Sends the upsert, if there is anything to send, then runs the finalizers. Every finalizer
     * runs even when one throws; the first failure is then thrown, with any others suppressed,
     * although the upsert was written.
     *
     * @return what the upsert did, or empty when there was nothing to send
     * @throws BulkUpsertFailedException when the upsert fails; it holds the upsert, which the
     *                                   builder no longer does
     */
    public Optional<BulkUpsertResult> execute() {
        // Take what is held first, so a finalizer can fill the builder again.
        var upsert = hasUpdates() ? toBulkUpsert() : null;
        var toRun = List.copyOf(finalizers);
        sections.clear();
        finalizers.clear();
        count = 0;

        Optional<BulkUpsertResult> result = Optional.empty();
        if (upsert != null) {
            try {
                result = Optional.ofNullable(client.bulkUpsert(upsert));
            } catch (ServiceClientException e) {
                throw new BulkUpsertFailedException(upsert, e);
            }
        }
        RuntimeException failure = null;
        for (var finalizer : toRun) {
            try {
                finalizer.run();
            } catch (RuntimeException e) {
                if (failure == null) {
                    failure = e;
                } else {
                    failure.addSuppressed(e);
                }
            }
        }
        if (failure != null) {
            throw failure;
        }
        return result;
    }

    /** The values of the section's identity fields, which name a row within its root. */
    private static String itemKey(Section<?, ?> section, ObjectNode item) {
        var key = JSON.MAPPER.createArrayNode();
        for (var field : section.identity()) {
            var value = item.get(field);
            key.add(value == null ? JSON.MAPPER.nullNode() : value);
        }
        return key.toString();
    }

    /** Deep-merges {@code source} into {@code target}: objects field by field, anything else replaced. */
    static void merge(ObjectNode target, ObjectNode source) {
        source.properties().forEach(entry -> {
            var name = entry.getKey();
            JsonNode value = entry.getValue();
            var current = target.get(name);
            if (current instanceof ObjectNode currentObject && value instanceof ObjectNode valueObject) {
                merge(currentObject, valueObject);
            } else {
                target.set(name, value.deepCopy());
            }
        });
    }
}
