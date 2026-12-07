// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package io.kaleido.sdk.subledger;

/**
 * What {@link BulkUpsertBuilder} does with an item for a row it already holds, since a bulk
 * body may name each row only once.
 */
public enum DuplicateStrategy {
    /**
     * Deep-merge into the one it holds: objects merge field by field, and any other value,
     * a list included, replaces the one held. A list is never joined to the one held, so adding
     * a journal entry twice does not double its postings.
     */
    MERGE,
    /** Keep the one it holds and drop the new one. */
    SKIP,
    /** Drop the one it holds and keep the new one. */
    REPLACE
}
