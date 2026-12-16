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
import java.util.function.Consumer;

import static io.kaleido.sdk.subledger.statemachine.Next.go;
import static io.kaleido.sdk.subledger.statemachine.Next.pass;
import static io.kaleido.sdk.subledger.statemachine.Next.stay;
import static io.kaleido.sdk.subledger.statemachine.Outcome.COMPLETED;
import static io.kaleido.sdk.subledger.statemachine.Outcome.FAILED;
import static io.kaleido.sdk.subledger.statemachine.StateMachine.ANY_STEP;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StateMachineDefinitionTest {

    private static void refused(String message, StateMachine.Builder<Void> definition) {
        assertEquals(message, assertThrows(IllegalArgumentException.class, definition::build).getMessage());
    }

    private static StateMachine.Builder<Void> define() {
        return StateMachine.<Void>define();
    }

    @Test
    void refusesATargetTheMachineDoesNotDefine() {
        refused("State a conditionSignaled.poke: goes to unknown state nowhere", define()
                .initial(go("a"))
                .state("a", s -> s.onConditionSignaled("poke",
                        Transition.to(List.of("done", "nowhere"), (ctx, input) -> go("done"))))
                .finalState("done", COMPLETED));
        refused("The machine's stepFailed.*: goes to unknown state nowhere", define()
                .initial(go("a"))
                .state("a")
                .onStepFailed(ANY_STEP, go("nowhere")));
        refused("State a then: goes to unknown state nowhere", define()
                .initial(go("a"))
                .state("a", s -> s.steps("x").then(go("nowhere"))));
    }

    @Test
    void refusesAnInitialTransitionToAnUnknownStateOrToNoneOrNoneAtAll() {
        refused("The initial transition goes to unknown state a", define().initial(go("a")).state("b"));
        refused("The initial transition goes to no state",
                define().initial(List.of(), (ctx, input) -> go("b")).state("b"));
        refused("The machine has no initial transition", define().state("b"));
    }

    /** A machine with a state {@code a} that has step x, a state {@code b} that has step y, and what the caller adds. */
    private static StateMachine.Builder<Void> withSteps(Consumer<StateMachine.StateBuilder<Void>> a) {
        return define()
                .initial(go("a"))
                .state("a", s -> a.accept(s.steps("x").then(go("done"))))
                .state("b", s -> s.steps("y").then(go("done")))
                .finalState("done", COMPLETED);
    }

    @Test
    void refusesAStepTransitionKeyedByAStepItCanNeverMatch() {
        refused("State a stepFailed.y: not a step of a", withSteps(a -> a.onStepFailed("y", go("done"))));
        refused("State a stepOutcome.q: not a step of the machine", withSteps(a -> a.onStepOutcome("q", go("done"))));
        refused("The machine's stepFailed.q: not a step of the machine",
                withSteps(a -> { }).onStepFailed("q", go("done")));

        assertDoesNotThrow(withSteps(a -> a.onStepOutcome(ANY_STEP, go("done")))::build);
        assertDoesNotThrow(withSteps(a -> a.onStepOutcome("y", go("done")))::build);
        assertDoesNotThrow(withSteps(a -> { }).onStepFailed("y", go("done"))::build);
    }

    @Test
    void refusesAConditionNameThatIsEmptyOrHoldsAStar() {
        refused("State a conditionSignaled: invalid condition name x.*",
                define().initial(go("a")).state("a", s -> s.onConditionSignaled("x.*", stay())));
        refused("The machine's conditionSignaled: invalid condition name ",
                define().initial(go("a")).state("a").onConditionSignaled("", stay()));
    }

    @Test
    void refusesStepsWithoutAThenAThenWithoutStepsAndAStepDeclaredTwice() {
        refused("State a has steps and no then",
                define().initial(go("a")).state("a", s -> s.steps("x")).finalState("done", COMPLETED));
        refused("State a has a then and no steps",
                define().initial(go("a")).state("a", s -> s.then(go("done"))).finalState("done", COMPLETED));
        refused("State a declares a step twice", define().initial(go("a"))
                .state("a", s -> s.steps("x").step("x", input -> true).then(go("done")))
                .finalState("done", COMPLETED));
    }

    @Test
    void refusesAStateOrATransitionDeclaredTwice() {
        assertEquals("State a is declared twice", assertThrows(IllegalArgumentException.class,
                () -> define().state("a").finalState("a", FAILED)).getMessage());
        assertEquals("State a conditionSignaled.poke is declared twice", assertThrows(IllegalArgumentException.class,
                () -> define().state("a", s -> s.onConditionSignaled("poke", stay()).onConditionSignaled("poke", stay())))
                .getMessage());
        assertEquals("The machine's stepFailed.* is declared twice", assertThrows(IllegalArgumentException.class,
                () -> define().onStepFailed(ANY_STEP, stay()).onStepFailed(ANY_STEP, stay())).getMessage());
    }

    @Test
    void readsBackItsStatesInDeclaredOrderWithTheirStepsAndOutcomes() {
        var machine = withSteps(a -> { }).finalState("failed", FAILED).build();

        assertEquals(List.of("a", "b", "done", "failed"), machine.states());
        assertEquals(List.of("x"), machine.stepsOf("a"));
        assertEquals(List.of(), machine.stepsOf("done"));
        assertEquals(COMPLETED, machine.finalOutcome("done").orElseThrow());
        assertTrue(machine.finalOutcome("a").isEmpty());
    }

    @Test
    void drawsOneArrowPerSourceAndTargetThenAmongThemAndTheMachinesOwnTransitionsFromOneNode() {
        var machine = define()
                .initial(go("start"))
                .state("start", s -> s.onConditionSignaled("poke", go("settling")))
                .state("settling", s -> s
                        .steps("settle")
                        .then(go("done"))
                        .onConditionSignaled("settle", Transition.staying((ctx, input) -> stay()))
                        .onConditionSignaled("cancelled", Transition.to(List.of("done"), (ctx, input) -> go("done")))
                        .onStepFailed("settle", go("failed")))
                .finalState("done", COMPLETED)
                .finalState("failed", FAILED)
                .onConditionSignaled("abort", Transition.to(List.of("failed"), (ctx, input) -> pass()))
                .build();

        assertEquals(List.of(
                "stateDiagram-v2",
                "    state \"any state\" as anyState",
                "    [*] --> start",
                "    start --> settling: conditionSignaled.poke",
                "    settling --> done: then<br/>conditionSignaled.cancelled",
                "    settling --> failed: stepFailed.settle",
                "    anyState --> failed: conditionSignaled.abort",
                "    done --> [*]",
                "    failed --> [*]",
                "    settling: settle"), List.of(machine.mermaid().split("\n")));
    }

    @Test
    void drawsTheMachinesStepFailedFromOneStepFailedNode() {
        var lines = List.of(withSteps(a -> { }).finalState("failed", FAILED)
                .onStepFailed(ANY_STEP, Transition.to(List.of("failed"), (ctx, input) -> go("failed")))
                .build().mermaid().split("\n"));

        assertTrue(lines.contains("    state \"step failed\" as stepFailed"));
        assertTrue(lines.contains("    stepFailed --> failed: stepFailed.*"));
    }

    // ── Expected states ──

    private static StateMachine.Builder<Void> trade(Consumer<StateMachine.StateBuilder<Void>> agreed) {
        return define()
                .initial(go("proposed"))
                .state("proposed", s -> s.onConditionSignaled("agreed", go("agreed")))
                .state("agreed", agreed)
                .state("recalled", s -> s
                        .onConditionSignaled("settled", go("settled"))
                        .onConditionSignaled("cancelled", go("refused")))
                .state("settled", s -> s.onConditionSignaled("poke", go("completed")))
                .state("refused", s -> s.onConditionSignaled("poke", go("rejected")))
                .finalState("completed", COMPLETED)
                .finalState("rejected", FAILED)
                .finalState("unresolved", FAILED)
                .onConditionSignaled("timeout", go("unresolved"));
    }

    private final StateMachine<Void> trade = trade(s -> s
            .onConditionSignaled("settled", go("settled"))
            .onConditionSignaled("cancel", go("recalled"))).build();

    @Test
    void listsTheReachableStatesThatCanCompleteFromAStateThatCan() {
        assertEquals(List.of("agreed", "recalled", "settled", "completed"), trade.findExpectedStates("proposed"));
        assertEquals(List.of("agreed", "settled", "completed"), trade.findExpectedStates("proposed", "recalled"));
    }

    @Test
    void listsTheReachableStatesThatCannotCompleteFromAStateThatCannot() {
        assertEquals(List.of("refused", "rejected", "unresolved"), trade.findExpectedStates("recalled", "recalled"));
        assertEquals(List.of("rejected", "unresolved"), trade.findExpectedStates("refused"));
        assertEquals(List.of(), trade.findExpectedStates("completed"));
    }

    @Test
    void followsAStatesThen() {
        var working = trade(s -> s.steps("commit").then(go("settled"))).build();

        assertEquals(List.of("settled", "completed"), working.findExpectedStates("agreed"));
    }

    @Test
    void exposesTheReachableStatesAndWhetherAStateCanComplete() {
        assertEquals(List.of("completed", "unresolved"), trade.reachableStates("settled").stream().sorted().toList());
        assertTrue(trade.canComplete("recalled"));
        assertFalse(trade.canComplete("recalled", "recalled"));
        assertTrue(trade.canComplete("agreed", "recalled"));
    }

    @Test
    void leadsOutOfEachStateWithStepsOnlyThroughTheMachinesStepFailed() {
        var machine = define()
                .initial(go("b"))
                .state("b", s -> s.steps("z").then(go("done")))
                .state("waiting", s -> s.onConditionSignaled("poke", go("done")))
                .finalState("done", COMPLETED)
                .finalState("failed", FAILED)
                .onStepFailed(ANY_STEP, go("failed"))
                .build();

        assertTrue(machine.reachableStates("b").contains("failed"));
        assertFalse(machine.reachableStates("waiting").contains("failed"));
    }
}
