// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package io.kaleido.sdk.subledger;

import com.fasterxml.jackson.annotation.JsonValue;

/** What a bulk upsert does with an item whose row already exists. */
public enum UpdateStrategy {
    /** Create the row; fail when it exists. */
    CREATE_ONLY("create_only"),
    /** Create the row; leave an existing one as it is. */
    CREATE_OR_IGNORE("create_or_ignore"),
    /** Create the row; replace an existing one. */
    CREATE_OR_REPLACE("create_or_replace");

    private final String value;

    UpdateStrategy(String value) {
        this.value = value;
    }

    @JsonValue
    public String value() {
        return value;
    }
}
