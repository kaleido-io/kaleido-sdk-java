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

package io.kaleido.sdk.subledger.statemachine;

import io.kaleido.sdk.subledger.model.TransactionOutcomeInput;

/** How a final state concludes a transaction. */
public enum Outcome {
    COMPLETED(TransactionOutcomeInput.StatusEnum.COMPLETED),
    FAILED(TransactionOutcomeInput.StatusEnum.FAILED);

    private final TransactionOutcomeInput.StatusEnum status;

    Outcome(TransactionOutcomeInput.StatusEnum status) {
        this.status = status;
    }

    /** The status written on the transaction's outcome. */
    public TransactionOutcomeInput.StatusEnum status() {
        return status;
    }
}
