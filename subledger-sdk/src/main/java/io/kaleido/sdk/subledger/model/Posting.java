// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package io.kaleido.sdk.subledger.model;

/** A posting as stored. {@code signedAmount} is positive for a credit. */
public record Posting(Long id, String urn, String bookUrn, String journalEntryUrn, String accountUrn, String assetUrn,
                      Direction direction, String amount, String signedAmount, String effectiveTime,
                      String created, String updated) {
}
