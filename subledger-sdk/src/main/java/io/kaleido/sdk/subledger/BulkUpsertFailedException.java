// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0

package io.kaleido.sdk.subledger;

import io.kaleido.sdk.core.http.ServiceClientException;

/**
 * A {@link BulkUpsertBuilder} or {@link BulkUpsertAutoFlush} could not send what it held. The
 * builder is cleared all the same, so the upsert that failed is kept here: send it again with
 * {@link SubledgerClient#bulkUpsert}, or log what was lost.
 */
public class BulkUpsertFailedException extends ServiceClientException {

    private final transient BulkUpsert upsert;

    public BulkUpsertFailedException(BulkUpsert upsert, ServiceClientException cause) {
        super(cause.getMessage(), cause.status(), cause.body(), cause);
        this.upsert = upsert;
    }

    /** The upsert that was not written. */
    public BulkUpsert upsert() {
        return upsert;
    }
}
