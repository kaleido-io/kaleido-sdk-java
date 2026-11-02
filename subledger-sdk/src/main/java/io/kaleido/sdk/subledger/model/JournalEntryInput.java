// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package io.kaleido.sdk.subledger.model;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.Map;

/**
 * A journal entry to post: at least two postings that net to zero per asset. {@code name} is the
 * entry's identity in its book, so posting the same name twice is how a replay is recognised.
 * Only the fields set are sent.
 *
 * @param type         an open-set classification, such as {@code transfer} (required)
 * @param causationUrn the occurrence the entry was booked from, as a canonical URN
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record JournalEntryInput(String name, String type, List<PostingInput> postings, String correlationId,
                                String causationUrn, Map<String, Object> info, Map<String, String> labels) {

    public static JournalEntryInput of(String name, String type, List<PostingInput> postings) {
        return new JournalEntryInput(name, type, postings, null, null, null, null);
    }

    public JournalEntryInput withCorrelationId(String correlationId) {
        return new JournalEntryInput(name, type, postings, correlationId, causationUrn, info, labels);
    }

    public JournalEntryInput withInfo(Map<String, Object> info) {
        return new JournalEntryInput(name, type, postings, correlationId, causationUrn, info, labels);
    }

    public JournalEntryInput withLabels(Map<String, String> labels) {
        return new JournalEntryInput(name, type, postings, correlationId, causationUrn, info, labels);
    }
}
