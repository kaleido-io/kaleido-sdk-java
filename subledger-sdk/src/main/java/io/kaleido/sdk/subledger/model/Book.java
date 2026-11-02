// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package io.kaleido.sdk.subledger.model;

import java.util.Map;

/** A book: the root every account, journal entry and position lives under. */
public record Book(Long id, String urn, String name, Map<String, Object> info, Map<String, String> labels,
                   String created, String updated) {
}
