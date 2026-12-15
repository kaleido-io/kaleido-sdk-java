// Copyright © 2026 Kaleido, Inc.
//
// SPDX-License-Identifier: Apache-2.0
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
//     http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.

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
