// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package io.kaleido.sdk.subledger.model;

/** The accounting classes an account can have. Liability and equity accounts are credit-normal. */
public final class AccountClass {
    private AccountClass() {}

    public static final String ASSET = "asset";
    public static final String LIABILITY = "liability";
    public static final String EQUITY = "equity";
    public static final String INCOME = "income";
    public static final String EXPENSE = "expense";
}
