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

import io.kaleido.sdk.subledger.BulkUpsertBuilder;
import io.kaleido.sdk.subledger.SubledgerReader;

/**
 * The environment a transition runs in.
 *
 * @param config    the handler's config; null when the machine needs none
 * @param subledger reads the subledger
 * @param builder   holds the rows the transition writes. It cannot be executed: the caller of
 *                  {@link StateMachine#evaluate} writes them, with the move, in one request. What
 *                  a transition adds is dropped when it passes
 * @param machine   the machine the transition belongs to
 * @param <C>       the type of the handler's config
 */
public record TransitionContext<C>(C config, SubledgerReader subledger, BulkUpsertBuilder builder,
                                   StateMachine<C> machine) {
}
