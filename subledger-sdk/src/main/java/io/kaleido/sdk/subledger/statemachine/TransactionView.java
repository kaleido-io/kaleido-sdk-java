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

import java.util.List;
import java.util.Map;

/**
 * The parts of a transaction that an evaluation updates, as updated so far. Hooks decide from
 * it, and read the transaction itself for data fixed when it was created.
 *
 * @param labels the transaction's labels, with those written earlier in this evaluation applied
 * @param legs   the names of the transaction's legs, including those added earlier in this
 *               evaluation
 */
public record TransactionView(Map<String, String> labels, List<String> legs) {
}
