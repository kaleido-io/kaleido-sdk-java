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

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static io.kaleido.sdk.subledger.statemachine.Fixtures.CTX;
import static io.kaleido.sdk.subledger.statemachine.Fixtures.event;
import static io.kaleido.sdk.subledger.statemachine.Fixtures.record;
import static io.kaleido.sdk.subledger.statemachine.Fixtures.stepsOf;
import static io.kaleido.sdk.subledger.statemachine.Next.go;
import static io.kaleido.sdk.subledger.statemachine.Next.pass;
import static io.kaleido.sdk.subledger.statemachine.Next.stay;
import static io.kaleido.sdk.subledger.statemachine.Outcome.COMPLETED;
import static io.kaleido.sdk.subledger.statemachine.Outcome.FAILED;
import static io.kaleido.sdk.subledger.statemachine.StateMachine.ANY_STEP;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The definition written as one nested expression, with {@code states} and {@code on} blocks. */
class NestedDefinitionTest {

    private record Config(String region) {
    }

    @Test
    void theNestedFormGivesTheMachineTheFlatFormGives() {
        StateMachine<Void> nested = StateMachine.define(machine -> machine
                .initial(go("accepted"))
                .states(states -> states
                        .state("accepted", state -> state
                                .steps("reserve")
                                .step("notify", input -> input.updatedTransaction().labels().containsKey("notify"))
                                .then(go("waiting"))
                                .on(on -> on
                                        .stepOutcome("reserve", Transition.staying((ctx, input) -> pass()))
                                        .stepFailed("reserve", go("failed"))))
                        .state("waiting", state -> state
                                .on(on -> on.conditionSignaled("settled", go("settled"))))
                        .state("parked")
                        .finalState("settled", COMPLETED)
                        .finalState("failed", FAILED))
                .on(on -> on
                        .stepFailed(ANY_STEP, Transition.to(List.of("failed"), (ctx, input) -> go("failed")))
                        .conditionSignaled("held", stay())));

        StateMachine<Void> flat = StateMachine.<Void>define()
                .initial(go("accepted"))
                .state("accepted", s -> s
                        .steps("reserve")
                        .step("notify", input -> input.updatedTransaction().labels().containsKey("notify"))
                        .then(go("waiting"))
                        .onStepOutcome("reserve", Transition.staying((ctx, input) -> pass()))
                        .onStepFailed("reserve", go("failed")))
                .state("waiting", s -> s.onConditionSignaled("settled", go("settled")))
                .state("parked")
                .finalState("settled", COMPLETED)
                .finalState("failed", FAILED)
                .onStepFailed(ANY_STEP, Transition.to(List.of("failed"), (ctx, input) -> go("failed")))
                .onConditionSignaled("held", stay())
                .build();

        assertEquals(flat.mermaid(), nested.mermaid());
        assertEquals(flat.states(), nested.states());
        assertEquals(List.of("reserve", "notify"), nested.stepsOf("accepted"));
        assertEquals(flat.findExpectedStates("accepted"), nested.findExpectedStates("accepted"));

        var created = event("transaction-created");
        assertEquals(stepsOf(flat.evaluate(CTX, record(), created)), stepsOf(nested.evaluate(CTX, record(), created)));
        assertEquals(List.of("reserve"), stepsOf(nested.evaluate(CTX, record(), created)));
    }

    @Test
    void theConfigTypeComesFromTheVariableAndReachesTheFunctions() {
        StateMachine<Config> machine = StateMachine.define(m -> m
                .initial(List.of("eu", "elsewhere"),
                        (ctx, input) -> go("EU".equals(ctx.config().region()) ? "eu" : "elsewhere"))
                .states(states -> states
                        .state("eu", state -> state
                                .step("report", (ctx, input) -> new StepDef.StepData(
                                        Map.of("region", ctx.config().region()), null))
                                .then(Transition.to(List.of("done"), (ctx, input) -> go("done"))))
                        .state("elsewhere")
                        .finalState("done", COMPLETED))
                .transactionFilter(transaction -> true));

        assertEquals(List.of("eu", "elsewhere", "done"), machine.states());
    }

    @Test
    void refusesAnInvalidDefinitionWhenItIsDefined() {
        assertEquals("State a then: goes to unknown state nowhere",
                assertThrows(IllegalArgumentException.class, () -> StateMachine.<Void>define(m -> m
                        .initial(go("a"))
                        .states(states -> states
                                .state("a", state -> state.steps("x").then(go("nowhere")))))).getMessage());
        assertEquals("State a stepFailed.x is declared twice",
                assertThrows(IllegalArgumentException.class, () -> StateMachine.<Void>define(m -> m
                        .initial(go("a"))
                        .states(states -> states
                                .state("a", state -> state
                                        .onStepFailed("x", stay())
                                        .on(on -> on.stepFailed("x", stay())))))).getMessage());
    }
}
