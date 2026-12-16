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

import io.kaleido.sdk.subledger.BulkUpsert;

/**
 * The result of evaluating an event.
 *
 * @param from the transaction's state before the event; null on its first evaluation
 * @param to   the transaction's state after the event, the same as {@code from} when it stays
 * @param body the rows to write, including the state transitions that record each move
 */
public record EvaluationResult(String from, String to, BulkUpsert body) {
}
