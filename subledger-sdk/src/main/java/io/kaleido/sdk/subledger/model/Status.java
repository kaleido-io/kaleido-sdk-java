// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package io.kaleido.sdk.subledger.model;

/**
 * The service's status.
 *
 * @param ready true when the server is ready
 */
public record Status(Boolean ready) {
}
