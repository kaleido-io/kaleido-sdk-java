// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package io.kaleido.sdk.subledger.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

/**
 * An account in a book.
 *
 * @param ownerUrn         the party that owns it
 * @param accountClass     {@code asset}, {@code liability}, {@code equity}, {@code income} or {@code expense}
 * @param parentAccountUrn the account it nests under, if any
 */
public record Account(Long id, String urn, String bookUrn, String name, String ownerUrn,
                      @JsonProperty("class") String accountClass,
                      String parentAccountUrn, Map<String, Object> info, Map<String, String> labels,
                      String created, String updated) {
}
