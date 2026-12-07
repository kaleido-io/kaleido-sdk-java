// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package io.kaleido.sdk.subledger;

/** A top-level group of a bulk body. Each has one field that names the root of its scoped sections. */
public enum BulkModule {
    REGISTRY("registry", null),
    ACCOUNTING("accounting", "bookUrn"),
    BLOCKCHAIN("blockchain", "chainUrn"),
    TOKEN("token", "tokenUrn"),
    LIFECYCLE("lifecycle", "transactionTypeUrn");

    private final String key;
    private final String rootField;

    BulkModule(String key, String rootField) {
        this.key = key;
        this.rootField = rootField;
    }

    /** The module's field in a bulk body. */
    public String key() {
        return key;
    }

    /** The field that names the root of the module's scoped sections, null when it has none. */
    public String rootField() {
        return rootField;
    }
}
