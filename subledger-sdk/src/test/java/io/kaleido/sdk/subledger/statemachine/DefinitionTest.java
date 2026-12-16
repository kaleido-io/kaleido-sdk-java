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

import static io.kaleido.sdk.subledger.statemachine.Definition.conditionSignaled;
import static io.kaleido.sdk.subledger.statemachine.Definition.finalState;
import static io.kaleido.sdk.subledger.statemachine.Definition.initial;
import static io.kaleido.sdk.subledger.statemachine.Definition.on;
import static io.kaleido.sdk.subledger.statemachine.Definition.prepareStep;
import static io.kaleido.sdk.subledger.statemachine.Definition.state;
import static io.kaleido.sdk.subledger.statemachine.Definition.stateMachine;
import static io.kaleido.sdk.subledger.statemachine.Definition.states;
import static io.kaleido.sdk.subledger.statemachine.Definition.step;
import static io.kaleido.sdk.subledger.statemachine.Definition.stepFailed;
import static io.kaleido.sdk.subledger.statemachine.Definition.stepOutcome;
import static io.kaleido.sdk.subledger.statemachine.Definition.steps;
import static io.kaleido.sdk.subledger.statemachine.Definition.then;
import static io.kaleido.sdk.subledger.statemachine.Definition.transactionFilter;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DefinitionTest {

    private record Config(String region) {
    }

    @Test
    void theNestedFormGivesTheMachineTheBuilderGives() {
        StateMachine<Void> nested = stateMachine(
                initial(go("accepted")),
                states(
                        state("accepted",
                                steps("reserve"),
                                step("notify", input -> input.updatedTransaction().labels().containsKey("notify")),
                                then(go("waiting")),
                                on(
                                        stepOutcome("reserve", Transition.staying((ctx, input) -> pass())),
                                        stepFailed("reserve", go("failed")))),
                        state("waiting",
                                on(conditionSignaled("settled", go("settled")))),
                        finalState("settled", COMPLETED),
                        finalState("failed", FAILED)),
                on(
                        stepFailed(ANY_STEP, Transition.to(List.of("failed"), (ctx, input) -> go("failed"))),
                        conditionSignaled("held", stay())));

        StateMachine<Void> built = StateMachine.<Void>define()
                .initial(go("accepted"))
                .state("accepted", s -> s
                        .steps("reserve")
                        .step("notify", input -> input.updatedTransaction().labels().containsKey("notify"))
                        .then(go("waiting"))
                        .onStepOutcome("reserve", Transition.staying((ctx, input) -> pass()))
                        .onStepFailed("reserve", go("failed")))
                .state("waiting", s -> s.onConditionSignaled("settled", go("settled")))
                .finalState("settled", COMPLETED)
                .finalState("failed", FAILED)
                .onStepFailed(ANY_STEP, Transition.to(List.of("failed"), (ctx, input) -> go("failed")))
                .onConditionSignaled("held", stay())
                .build();

        assertEquals(built.mermaid(), nested.mermaid());
        assertEquals(built.states(), nested.states());
        assertEquals(List.of("reserve", "notify"), nested.stepsOf("accepted"));
        assertEquals(built.findExpectedStates("accepted"), nested.findExpectedStates("accepted"));

        var created = event("transaction-created");
        assertEquals(stepsOf(built.evaluate(CTX, record(), created)), stepsOf(nested.evaluate(CTX, record(), created)));
        assertEquals(List.of("reserve"), stepsOf(nested.evaluate(CTX, record(), created)));
    }

    @Test
    void theConfigTypeComesFromTheVariableAndReachesTheFunctions() {
        StateMachine<Config> machine = stateMachine(
                initial(List.of("eu", "elsewhere"),
                        (ctx, input) -> go("EU".equals(ctx.config().region()) ? "eu" : "elsewhere")),
                states(
                        state("eu",
                                step("report", (ctx, input) -> new StepDef.StepData(
                                        Map.of("region", ctx.config().region()), null)),
                                then(Transition.to(List.of("done"), (ctx, input) -> go("done")))),
                        state("elsewhere"),
                        finalState("done", COMPLETED)),
                transactionFilter(transaction -> true),
                prepareStep((step, input) -> step));

        assertEquals(List.of("eu", "elsewhere", "done"), machine.states());
    }

    @Test
    void refusesWhatTheBuilderRefuses() {
        assertEquals("State a then: goes to unknown state nowhere",
                assertThrows(IllegalArgumentException.class, () -> Definition.<Void>stateMachine(
                        initial(go("a")),
                        states(state("a", steps("x"), then(go("nowhere")))))).getMessage());
        assertEquals("The machine has no initial transition",
                assertThrows(IllegalArgumentException.class, () -> Definition.<Void>stateMachine(
                        states(state("a")))).getMessage());
    }

    @Test
    void refusesAStepOutcomeAmongTheMachinesTransitions() {
        assertEquals("The machine's stepOutcome.x: only a state has stepOutcome transitions",
                assertThrows(IllegalArgumentException.class, () -> Definition.<Void>stateMachine(
                        initial(go("a")),
                        states(state("a")),
                        on(stepOutcome("x", stay())))).getMessage());
    }

    @Test
    void aPartCanBeDeclaredOnceAndUsedInSeveralMachines() {
        Definition.On<Void> failures = on(stepFailed(ANY_STEP, go("failed")));
        Definition.StateDef<Void> failed = finalState("failed", FAILED);

        StateMachine<Void> one = stateMachine(initial(go("a")),
                states(state("a", steps("x"), then(go("failed"))), failed), failures);
        StateMachine<Void> two = stateMachine(initial(go("b")),
                states(state("b", steps("y"), then(go("failed"))), failed), failures);

        assertEquals(List.of("a", "failed"), one.states());
        assertEquals(List.of("b", "failed"), two.states());
        assertFalse(one.mermaid().equals(two.mermaid()));
    }
}
