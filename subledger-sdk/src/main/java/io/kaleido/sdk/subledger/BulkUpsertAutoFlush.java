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

import io.kaleido.sdk.subledger.model.BulkUpsertResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Wraps a {@link BulkUpsertBuilder} and sends its rows each time it holds {@code flushAt} of
 * them, so no request carries more. Call {@link #execute()} at the end of a batch to send what
 * is left.
 *
 * <pre>{@code
 * var batch = subledger.newBulkUpsertBuilder(SectionSettings.of(UpdateStrategy.CREATE_OR_IGNORE)).autoFlush(500);
 * for (TransferInput transfer : transfers) {
 *     batch.add(Section.TOKEN_TRANSFERS, "usdc", transfer);
 * }
 * batch.execute();
 * }</pre>
 *
 * <p>Repeats of a row are combined only while the row is held: an item for a row that was
 * already sent goes out again as an item of its own, and under
 * {@link UpdateStrategy#CREATE_OR_REPLACE} replaces the row with only what that item has.
 *
 * <p>When a flush fails, the add that caused it throws {@link BulkUpsertFailedException} with
 * the rows that were not written; rows sent by earlier flushes stay written. An {@code addAll}
 * stops there, so the items of its list that follow the one that caused the flush are neither
 * written nor in the exception. To recover, add the whole list again: with
 * {@link UpdateStrategy#CREATE_OR_IGNORE} or {@link UpdateStrategy#CREATE_OR_REPLACE} the rows
 * already written are not an error, where {@link UpdateStrategy#CREATE_ONLY} would reject them.
 */
public final class BulkUpsertAutoFlush {

    private static final Logger log = LoggerFactory.getLogger(BulkUpsertAutoFlush.class);

    private final BulkUpsertBuilder builder;
    private final int flushAt;
    private long flushedCount;
    private Consumer<BulkUpsertResult> onFlush = result -> {
    };

    BulkUpsertAutoFlush(BulkUpsertBuilder builder, int flushAt) {
        if (flushAt < 1) {
            throw new IllegalArgumentException("flushAt must be at least 1");
        }
        this.builder = builder;
        this.flushAt = flushAt;
    }

    /** As {@link BulkUpsertBuilder}'s add, flushing as the threshold is reached. */
    public <I> BulkUpsertAutoFlush add(Section.Unscoped<I, ?> section, I item) {
        return addRaw(section, null, Collections.singletonList(item), null, DuplicateStrategy.MERGE);
    }

    /** As {@link BulkUpsertBuilder}'s add, flushing as the threshold is reached. */
    public <I> BulkUpsertAutoFlush add(Section.Unscoped<I, ?> section, I item, DuplicateStrategy duplicates) {
        return addRaw(section, null, Collections.singletonList(item), null, duplicates);
    }

    /** As {@link BulkUpsertBuilder}'s add, flushing as the threshold is reached. */
    public <I> BulkUpsertAutoFlush add(Section.Scoped<I, ?> section, String root, I item) {
        return addRaw(section, root, Collections.singletonList(item), null, DuplicateStrategy.MERGE);
    }

    /** As {@link BulkUpsertBuilder}'s add, flushing as the threshold is reached. */
    public <I> BulkUpsertAutoFlush add(Section.Scoped<I, ?> section, String root, I item,
            DuplicateStrategy duplicates) {
        return addRaw(section, root, Collections.singletonList(item), null, duplicates);
    }

    /** As {@link BulkUpsertBuilder}'s add, flushing as the threshold is reached. */
    public <I> BulkUpsertAutoFlush add(Section.Scoped<I, ?> section, String root, I item,
            UpdateStrategy updateStrategy) {
        return addRaw(section, root, Collections.singletonList(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /** As {@link BulkUpsertBuilder}'s add, flushing as the threshold is reached. */
    public <I> BulkUpsertAutoFlush add(Section.Scoped<I, ?> section, String root, I item,
            UpdateStrategy updateStrategy, DuplicateStrategy duplicates) {
        return addRaw(section, root, Collections.singletonList(item), updateStrategy, duplicates);
    }

    /**
     * As {@link BulkUpsertBuilder}'s addAll, flushing as the threshold is reached.
     *
     * @throws BulkUpsertFailedException when a flush fails. Items earlier in the list may
     *                                   already be written and those after the failure were not
     *                                   added, so retry with the whole list and an update
     *                                   strategy that accepts existing rows
     */
    public <I> BulkUpsertAutoFlush addAll(Section.Unscoped<I, ?> section, List<? extends I> items) {
        return addRaw(section, null, items, null, DuplicateStrategy.MERGE);
    }

    /**
     * As {@link BulkUpsertBuilder}'s addAll, flushing as the threshold is reached.
     *
     * @throws BulkUpsertFailedException as {@link #addAll(Section.Unscoped, List)}
     */
    public <I> BulkUpsertAutoFlush addAll(Section.Scoped<I, ?> section, String root, List<? extends I> items) {
        return addRaw(section, root, items, null, DuplicateStrategy.MERGE);
    }

    /**
     * As {@link BulkUpsertBuilder#addRaw}.
     *
     * @throws BulkUpsertFailedException as {@link #addAll(Section.Unscoped, List)}
     */
    public BulkUpsertAutoFlush addRaw(Section<?, ?> section, String root, List<?> items,
            UpdateStrategy updateStrategy, DuplicateStrategy duplicates) {
        // One at a time, so a long list is sent in requests of the flush size.
        for (var item : items) {
            builder.addRaw(section, root, Collections.singletonList(item), updateStrategy, duplicates);
            if (builder.count() >= flushAt) {
                execute();
            }
        }
        return this;
    }

    /** As {@link BulkUpsertBuilder#configure}. */
    public BulkUpsertAutoFlush configure(Section<?, ?> section, SectionSettings settings) {
        builder.configure(section, settings);
        return this;
    }

    /** Runs after the next successful flush. */
    public BulkUpsertAutoFlush addFinalizer(Runnable finalizer) {
        builder.addFinalizer(finalizer);
        return this;
    }

    /**
     * Receives the result of every flush, for sections that ask for rows or status; a flush
     * that an add causes has no other way to return it.
     */
    public BulkUpsertAutoFlush onFlush(Consumer<BulkUpsertResult> onFlush) {
        this.onFlush = onFlush;
        return this;
    }

    /** How many rows have been sent so far. */
    public long flushedCount() {
        return flushedCount;
    }

    /** How many rows have been added and not lost to a failed flush: those sent and those still held. */
    public long totalCount() {
        return flushedCount + builder.count();
    }

    /**
     * Sends the rows held, if any, then runs the finalizers. The rows count as sent even when a
     * finalizer throws, since they were written by then.
     *
     * @return what this flush did, or empty when there was nothing to send
     * @throws BulkUpsertFailedException when the upsert fails; it holds the rows not written
     */
    public Optional<BulkUpsertResult> execute() {
        var flushing = builder.count();
        log.debug("Flushing {} updates (total={})", flushing, totalCount());
        // Counted as soon as they are written: a finalizer that throws does not undo the write.
        var result = builder.execute(() -> flushedCount += flushing);
        result.ifPresent(onFlush);
        return result;
    }
}
