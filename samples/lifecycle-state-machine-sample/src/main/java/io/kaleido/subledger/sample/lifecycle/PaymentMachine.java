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

package io.kaleido.subledger.sample.lifecycle;

import io.kaleido.sdk.subledger.model.TransactionOutcomeInput;
import io.kaleido.sdk.subledger.statemachine.StateMachine;
import io.kaleido.sdk.subledger.statemachine.Transition;

import java.util.List;

import static io.kaleido.sdk.subledger.statemachine.Definition.finalState;
import static io.kaleido.sdk.subledger.statemachine.Definition.initial;
import static io.kaleido.sdk.subledger.statemachine.Definition.on;
import static io.kaleido.sdk.subledger.statemachine.Definition.state;
import static io.kaleido.sdk.subledger.statemachine.Definition.stateMachine;
import static io.kaleido.sdk.subledger.statemachine.Definition.states;
import static io.kaleido.sdk.subledger.statemachine.Definition.stepFailed;
import static io.kaleido.sdk.subledger.statemachine.Definition.steps;
import static io.kaleido.sdk.subledger.statemachine.Definition.then;
import static io.kaleido.sdk.subledger.statemachine.Next.go;
import static io.kaleido.sdk.subledger.statemachine.Outcome.COMPLETED;
import static io.kaleido.sdk.subledger.statemachine.Outcome.FAILED;

/**
 * A simple payment lifecycle. Each state is a fact about the payment. In {@code accepted} the
 * payment runs the reserve step, then the settle step, and then becomes settled. Any failed step
 * makes it failed. Entering either final state concludes the payment.
 */
public final class PaymentMachine {

    private PaymentMachine() {
    }

    public static final StateMachine<Void> PAYMENT = stateMachine(
            initial(go("accepted")),
            states(
                    state("accepted",
                            steps("reserve", "settle"),
                            then(go("settled"))),
                    finalState("settled", COMPLETED),
                    finalState("failed", FAILED)),
            on(
                    stepFailed(StateMachine.ANY_STEP, Transition.to(List.of("failed"), (ctx, input) -> {
                        var step = StateMachine.stepOf(input.transaction(), input.event());
                        return go("failed", new TransactionOutcomeInput()
                                .error(step.map(s -> s.getName()).orElse("a step") + " failed"));
                    }))));
}
