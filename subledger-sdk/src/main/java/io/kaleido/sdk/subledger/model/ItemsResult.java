// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package io.kaleido.sdk.subledger.model;

import java.util.List;

/**
 * A page of a list or query.
 *
 * @param count    how many items this page holds
 * @param allItems true when the page holds every matching item
 * @param items    the items
 * @param <T>      the item type
 */
public record ItemsResult<T>(Long count, Boolean allItems, List<T> items) {
}
