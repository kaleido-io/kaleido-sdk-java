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
