// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package io.kaleido.sdk.subledger.model;

import java.util.List;
import java.util.Map;

/** A journal entry as stored; {@code postings} is present when the read asked for children. */
public record JournalEntry(Long id, String urn, String bookUrn, String name, String type, String correlationId,
                           String causationUrn, List<Posting> postings, Map<String, Object> info,
                           Map<String, String> labels, String created, String updated) {
}
