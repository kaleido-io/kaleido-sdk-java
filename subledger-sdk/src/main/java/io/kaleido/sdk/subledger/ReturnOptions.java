// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package io.kaleido.sdk.subledger;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * What a section of a bulk upsert reports back; by default nothing.
 *
 * @param returnRows   include the rows written or replayed
 * @param returnLabels include labels on the returned rows
 * @param returnStatus include which rows were created, updated and ignored
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ReturnOptions(Boolean returnRows, Boolean returnLabels, Boolean returnStatus) {

    /** Return the rows. */
    public static final ReturnOptions ROWS = new ReturnOptions(true, null, null);

    /** Return which rows were created, updated and ignored. */
    public static final ReturnOptions STATUS = new ReturnOptions(null, null, true);

    public ReturnOptions withRows() {
        return new ReturnOptions(true, returnLabels, returnStatus);
    }

    public ReturnOptions withLabels() {
        return new ReturnOptions(returnRows, true, returnStatus);
    }

    public ReturnOptions withStatus() {
        return new ReturnOptions(returnRows, returnLabels, true);
    }
}
