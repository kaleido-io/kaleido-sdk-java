// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package io.kaleido.sdk.subledger.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

/**
 * An account to create. {@code ownerUrn} and {@code class} are required and immutable; the owner
 * is a registry party, by URN or name. Only the fields set are sent.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AccountInput(String name, String ownerUrn, @JsonProperty("class") String accountClass,
                           String parentAccountUrn, Map<String, Object> info, Map<String, String> labels) {

    public static AccountInput of(String name, String ownerUrn, String accountClass) {
        return new AccountInput(name, ownerUrn, accountClass, null, null, null);
    }

    public AccountInput withLabels(Map<String, String> labels) {
        return new AccountInput(name, ownerUrn, accountClass, parentAccountUrn, info, labels);
    }

    public AccountInput withInfo(Map<String, Object> info) {
        return new AccountInput(name, ownerUrn, accountClass, parentAccountUrn, info, labels);
    }
}
