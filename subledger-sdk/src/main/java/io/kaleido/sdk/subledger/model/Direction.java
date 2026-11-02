// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package io.kaleido.sdk.subledger.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/** A posting's side. A position's balance is its credits less its debits. */
public enum Direction {
    @JsonProperty("debit") DEBIT,
    @JsonProperty("credit") CREDIT
}
