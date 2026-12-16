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

import java.util.Objects;

/**
 * What a transition returns: a move to a state, a stay, or a pass of the event to the next
 * matching transition.
 *
 * <pre>{@code
 * import static io.kaleido.sdk.subledger.statemachine.Next.*;
 *
 * return amount.signum() > 0 ? go("accepted") : go("failed", new TransactionOutcomeInput().error("no amount"));
 * }</pre>
 */
public sealed interface Next permits Next.Go, Next.StayOrPass {

    /** What a transition that cannot move the transaction returns. */
    sealed interface StayOrPass extends Next permits Stay, Pass {
    }

    /**
     * A move to {@code state}.
     *
     * @param outcome the transaction's outcome, for a move to a final state; null for none. Its
     *                error, info, labels and cause are written; its {@code causationUrn} defaults
     *                to the event, and the final state gives the status
     */
    record Go(String state, TransactionOutcomeInput outcome) implements Next {
        public Go {
            Objects.requireNonNull(state, "state");
        }
    }

    /** Keeping the current state. */
    record Stay() implements StayOrPass {
    }

    /** Passing the event to the next matching transition. */
    record Pass() implements StayOrPass {
    }

    /** Move to {@code state}. */
    static Go go(String state) {
        return new Go(state, null);
    }

    /** Move to {@code state}, a final state, writing {@code outcome}. */
    static Go go(String state, TransactionOutcomeInput outcome) {
        return new Go(state, outcome);
    }

    /** Keep the current state. */
    static Stay stay() {
        return new Stay();
    }

    /** Pass the event to the next matching transition. */
    static Pass pass() {
        return new Pass();
    }
}
