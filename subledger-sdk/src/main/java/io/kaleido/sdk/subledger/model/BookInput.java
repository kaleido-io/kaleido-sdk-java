// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package io.kaleido.sdk.subledger.model;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.Map;

/** A book to create. Only the fields set are sent. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record BookInput(String name, Map<String, Object> info, Map<String, String> labels) {

    public static BookInput named(String name) {
        return new BookInput(name, null, null);
    }
}
