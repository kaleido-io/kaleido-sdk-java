// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package io.kaleido.sdk.subledger.model;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * One leg of a journal entry.
 *
 * @param accountUrn    the account, by URN or name path, in the entry's book
 * @param assetUrn      the registry asset the amount is in, by URN or name
 * @param amount        a positive integer in the asset's minor units, as a base-10 string
 * @param effectiveTime when the movement took effect (RFC 3339); never defaulted by the service
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PostingInput(String accountUrn, String assetUrn, Direction direction, String amount,
                           String effectiveTime) {

    public static PostingInput debit(String accountUrn, String assetUrn, String amount, String effectiveTime) {
        return new PostingInput(accountUrn, assetUrn, Direction.DEBIT, amount, effectiveTime);
    }

    public static PostingInput credit(String accountUrn, String assetUrn, String amount, String effectiveTime) {
        return new PostingInput(accountUrn, assetUrn, Direction.CREDIT, amount, effectiveTime);
    }
}
