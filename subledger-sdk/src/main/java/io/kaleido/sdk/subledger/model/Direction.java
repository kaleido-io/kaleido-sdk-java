// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package io.kaleido.sdk.subledger.model;

/** A posting's side. A position's balance is its credits less its debits. */
public final class Direction {
    private Direction() {}

    public static final String DEBIT = "debit";
    public static final String CREDIT = "credit";
}
