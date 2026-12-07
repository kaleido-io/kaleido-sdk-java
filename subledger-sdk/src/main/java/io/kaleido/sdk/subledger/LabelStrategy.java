// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package io.kaleido.sdk.subledger;

import com.fasterxml.jackson.annotation.JsonValue;

/** What a bulk upsert does with an item's labels when the row already has them. */
public enum LabelStrategy {
    CREATE_OR_UPDATE("create_or_update"),
    CREATE_OR_IGNORE("create_or_ignore");

    private final String value;

    LabelStrategy(String value) {
        this.value = value;
    }

    @JsonValue
    public String value() {
        return value;
    }
}
