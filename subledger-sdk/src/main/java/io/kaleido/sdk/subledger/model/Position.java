// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package io.kaleido.sdk.subledger.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * The running totals of one asset in one account. {@code balance} is credits less debits;
 * {@code normalBalance} is the balance on the account class's normal side. Amounts are base-10
 * strings in the asset's minor units.
 */
public record Position(Long id, String bookUrn, String accountUrn, String assetUrn,
                       @JsonProperty("class") String accountClass,
                       String debits, String credits, String balance, String normalBalance,
                       String created, String updated) {
}
