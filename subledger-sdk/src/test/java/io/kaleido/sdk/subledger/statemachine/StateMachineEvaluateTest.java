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

import io.kaleido.sdk.subledger.BulkQuery;
import io.kaleido.sdk.subledger.BulkUpsertBuilder;
import io.kaleido.sdk.subledger.Section;
import io.kaleido.sdk.subledger.SectionSettings;
import io.kaleido.sdk.subledger.UpdateStrategy;
import io.kaleido.sdk.subledger.model.BulkQueryResult;
import io.kaleido.sdk.subledger.model.Condition;
import io.kaleido.sdk.subledger.model.Event;
import io.kaleido.sdk.subledger.model.LegInput;
import io.kaleido.sdk.subledger.model.Step;
import io.kaleido.sdk.subledger.model.StepOutcome;
import io.kaleido.sdk.subledger.model.StepOutcomeInput;
import io.kaleido.sdk.subledger.model.Transaction;
import io.kaleido.sdk.subledger.model.TransactionInput;
import io.kaleido.sdk.subledger.model.TransactionOutcomeInput;
import io.kaleido.sdk.subledger.statemachine.StepDef.StepData;
import io.kaleido.sdk.subledger.statemachine.StepDef.WhenInput;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static io.kaleido.sdk.subledger.model.Step.StatusEnum.COMPLETED;
import static io.kaleido.sdk.subledger.model.Step.StatusEnum.FAILED;
import static io.kaleido.sdk.subledger.statemachine.Fixtures.*;
import static io.kaleido.sdk.subledger.statemachine.Next.go;
import static io.kaleido.sdk.subledger.statemachine.Next.pass;
import static io.kaleido.sdk.subledger.statemachine.Next.stay;
import static io.kaleido.sdk.subledger.statemachine.StateMachine.ANY_STEP;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StateMachineEvaluateTest {

    private static StateMachine.Builder<Void> define() {
        return StateMachine.<Void>define();
    }

    private static void refused(String message, Supplier<?> evaluation) {
        var thrown = assertThrows(StateMachineException.class, evaluation::get);
        assertTrue(thrown.getMessage().contains(message), thrown.getMessage());
    }

    private static String to(Optional<EvaluationResult> result) {
        return result.orElseThrow().to();
    }

    @Nested
    class Matching {

        @Test
        void ordersTheStatesMatchesThenTheMachinesOwnExceptInAFinalState() {
            var tried = new ArrayList<String>();
            class Entries {
                Transition<Void> entry(String key) {
                    return Transition.to(List.of(), (ctx, input) -> {
                        tried.add(key);
                        return pass();
                    });
                }
            }
            var e = new Entries();
            var machine = define()
                    .initial(go("a"))
                    .state("a", s -> s
                            .steps("x")
                            .then(go("done"))
                            .onStepFailed(ANY_STEP, e.entry("a failed *"))
                            .onStepFailed("x", e.entry("a failed x"))
                            .onStepOutcome("x", e.entry("a outcome x")))
                    .state("b", s -> s.onConditionSignaled("poke", e.entry("b poke")))
                    .state("c", s -> s
                            .onStepOutcome(ANY_STEP, e.entry("c outcome *"))
                            .onStepOutcome("x", e.entry("c outcome x")))
                    .finalState("done", Outcome.COMPLETED)
                    .finalState("failed", Outcome.FAILED)
                    .onConditionSignaled("poke", e.entry("any poke"))
                    .onStepFailed(ANY_STEP, e.entry("any failed *"))
                    .onStepFailed("x", e.entry("any failed x"))
                    .build();
            class Keys {
                List<String> of(Transaction transaction, Event event) {
                    tried.clear();
                    machine.evaluate(CTX, transaction, event);
                    return List.copyOf(tried);
                }

                List<String> x(String state, Step.StatusEnum status) {
                    return of(inState(state, step("x", "a", status)), outcome("x"));
                }
            }
            var keys = new Keys();

            assertEquals(List.of("a failed x", "a outcome x", "a failed *", "any failed x", "any failed *"),
                    keys.x("a", FAILED));
            assertEquals(List.of("a outcome x"), keys.x("a", COMPLETED));
            assertEquals(List.of("c outcome x", "c outcome *"), keys.x("c", FAILED));
            assertEquals(List.of("b poke", "any poke"), keys.of(inState("b"), signaled("poke")));
            assertEquals(List.of(), keys.of(inState("failed"), signaled("poke")));
        }

        @Test
        void passesTheEventToTheNextMatchOnPassDiscardingWhatTheTransitionAdded() {
            var machine = define()
                    .initial(go("a"))
                    .state("a", s -> s
                            .steps("x")
                            .then(go("done"))
                            .onStepFailed("x", Transition.staying((ctx, input) -> {
                                ctx.builder().add(Section.LIFECYCLE_LEGS, TYPE, new LegInput().name("discarded"));
                                return pass();
                            })))
                    .finalState("done", Outcome.COMPLETED)
                    .finalState("failed", Outcome.FAILED)
                    .onStepFailed(ANY_STEP, go("failed"))
                    .build();

            var result = machine.evaluate(CTX, inState("a", step("x", "a", FAILED)), outcome("x"));

            assertEquals("failed", to(result));
            assertFalse(result.orElseThrow().body().json().path("lifecycle").has("legs"));
        }

        @Test
        void matchesAConditionByItsWholeNameDotsIncluded() {
            var machine = define()
                    .initial(go("a"))
                    .state("a", s -> s.onConditionSignaled("kyc.check", go("done")).onConditionSignaled("mint", go("done")))
                    .finalState("done", Outcome.COMPLETED)
                    .build();

            assertEquals("done", to(machine.evaluate(CTX, inState("a"), signaled("kyc.check", "42"))));
            assertTrue(machine.evaluate(CTX, inState("a"), signaled("minted")).isEmpty());
            assertTrue(machine.evaluate(CTX, inState("a"), signaled("kyc")).isEmpty());
        }
    }

    @Nested
    class StepOutcomes {

        private final StateMachine<Void> machine = define()
                .initial(go("a"))
                .state("a", s -> s
                        .steps("x", "y")
                        .then(go("b"))
                        .onConditionSignaled("cancel", go("cancelling"))
                        .onStepFailed("y", go("retrying")))
                .state("b", s -> s.steps("z").then(go("done")).onStepOutcome("x", go("retrying")))
                .state("cancelling", s -> s.onStepOutcome(ANY_STEP, Transition.to(List.of("cancelled", "failed"),
                        (ctx, input) -> StateMachine.stepOf(input.transaction(), input.event()).orElseThrow()
                                .getStatus() == COMPLETED ? go("cancelled") : go("failed"))))
                .state("waiting", s -> s.onConditionSignaled("poke", go("done")))
                .finalState("done", Outcome.COMPLETED)
                .finalState("retrying", Outcome.FAILED)
                .finalState("cancelled", Outcome.FAILED)
                .finalState("failed", Outcome.FAILED)
                .onStepFailed(ANY_STEP, Transition.to(List.of("failed"), (ctx, input) -> go("failed",
                        new TransactionOutcomeInput().error(input.event().getName() + " failed"))))
                .build();

        private Optional<EvaluationResult> settled(String name, String addedIn, String state, Step.StatusEnum status) {
            return machine.evaluate(CTX, inState(state, step(name, addedIn, status)), outcome(name));
        }

        @Test
        void runsTheMachinesStepFailedWhenAStepOfTheCurrentStateFails() {
            var result = settled("x", "a", "a", FAILED);

            assertEquals("failed", to(result));
            assertEquals("failed", outcomesOf(result).get(0).get("status").asText());
            assertEquals("step-outcome.x failed", outcomesOf(result).get(0).get("error").asText());
        }

        @Test
        void runsTheStatesStepFailedForTheStepBeforeTheMachines() {
            assertEquals("retrying", to(settled("y", "a", "a", FAILED)));
        }

        @Test
        void runsNoStepFailedForAStepOfAStateTheTransactionHasLeft() {
            assertTrue(settled("y", "a", "b", FAILED).isEmpty());
        }

        @Test
        void runsNoStepFailedForACompletedStep() {
            var result = machine.evaluate(CTX, planned("a", "x,y", step("x", "a", COMPLETED)), outcome("x"));

            assertEquals(List.of("y"), stepsOf(result));
        }

        @Test
        void runsAStatesStepOutcomeForAStepOnEitherOutcomeWhicheverStateAddedIt() {
            assertEquals("retrying", to(settled("x", "a", "b", COMPLETED)));
            assertEquals("retrying", to(settled("x", "a", "b", FAILED)));
        }

        @Test
        void runsAStepOutcomeForAnyStepOnTheOutcomeOfAStepAddedInAnEarlierState() {
            assertEquals("cancelled", to(settled("x", "a", "cancelling", COMPLETED)));
            assertEquals("failed", to(settled("x", "a", "cancelling", FAILED)));
        }

        @Test
        void staysWhenTheMachinesStepFailedPasses() {
            var passing = define()
                    .initial(go("a"))
                    .state("a", s -> s.steps("x").then(go("done")))
                    .finalState("done", Outcome.COMPLETED)
                    .onStepFailed(ANY_STEP, Transition.staying((ctx, input) -> pass()))
                    .build();

            assertTrue(passing.evaluate(CTX, inState("a", step("x", "a", FAILED)), outcome("x")).isEmpty());
        }
    }

    @Nested
    class Evaluate {

        /** The steps of the base machine's {@code accepted} state. */
        private static final Consumer<StateMachine.StateBuilder<Void>> ACCEPTED = s -> s
                .step("fund", input -> "10".equals(input.updatedTransaction().labels().get("amount")))
                .steps("move", "report")
                .then(go("completed"));

        /** The base machine, with the given {@code accepted} state. */
        private static StateMachine.Builder<Void> base(Consumer<StateMachine.StateBuilder<Void>> accepted) {
            return define()
                    .initial(go("received"))
                    .state("received", s -> s
                            .steps("check")
                            .then(Transition.to(List.of("accepted"), (ctx, input) -> {
                                ctx.builder().add(Section.LIFECYCLE_TRANSACTIONS, TYPE, new TransactionInput()
                                        .name(input.transaction().getName()).labels(Map.of("amount", "10")));
                                return go("accepted");
                            }))
                            .onConditionSignaled("hold", stay()))
                    .state("accepted", accepted)
                    .finalState("completed", Outcome.COMPLETED)
                    .finalState("failed", Outcome.FAILED)
                    .onStepFailed(ANY_STEP, Transition.to(List.of("failed"),
                            (ctx, input) -> go("failed", new TransactionOutcomeInput().error("E|boom"))));
        }

        private static StateMachine.Builder<Void> base() {
            return base(ACCEPTED);
        }

        private final StateMachine<Void> machine = base().build();

        @Test
        void ignoresTheTransactionCreatedEventOfATransactionThatHasConcluded() {
            var concluded = record().status(Transaction.StatusEnum.COMPLETED);

            assertTrue(machine.evaluate(CTX, concluded, event("transaction-created")).isEmpty());
        }

        @Test
        void entersTheInitialStateOnATransactionsFirstEvaluationAddingItsFirstStep() {
            var result = machine.evaluate(CTX, record(), event("transaction-created"));

            assertNull(result.orElseThrow().from());
            assertEquals("received", to(result));
            assertEquals(List.of(json("""
                    {'name': 'transaction-created.received', 'transactionUrn': '%s', 'to': 'received',
                     'causationUrn': '%s:event=transaction-created',
                     'info': {'path': 'initial', 'plannedSteps': ['check'], 'expectedStates': ['accepted', 'completed']}}
                    """.formatted(TX, TX))), movesOf(result));
            assertTrue(labelsOf(result).isMissingNode());
            assertEquals(json("""
                    [{'transactionTypeUrn': '%s', 'updateStrategy': 'create_or_ignore', 'labelStrategy': 'create_or_ignore',
                      'items': [{'name': 'check', 'transactionUrn': '%s', 'labels': {'state': 'received'}}]}]
                    """.formatted(TYPE, TX)), result.orElseThrow().body().json().at("/lifecycle/steps"));
        }

        @Test
        void takesTheInitialTransitionOnATransactionsFirstEvaluationWithWhatItAdds() {
            var started = base().initial(List.of("received", "accepted"), (ctx, input) -> {
                ctx.builder().add(Section.LIFECYCLE_LEGS, TYPE, new LegInput().name(input.transaction().getName()));
                return go("accepted");
            }).build();

            var result = started.evaluate(CTX, record(), event("transaction-created"));

            assertNull(result.orElseThrow().from());
            assertEquals("accepted", to(result));
            assertEquals(json("['move', 'report']"), infoOf(result).get("plannedSteps"));
            assertEquals(json("[{'name': 'tx1'}]"), result.orElseThrow().body().json().at("/lifecycle/legs/0/items"));
            assertEquals(List.of("move"), stepsOf(result));
        }

        @Test
        void refusesToAddAStepThatAnotherStateAlreadyAdded() {
            var twice = define()
                    .initial(go("a"))
                    .state("a", s -> s.onConditionSignaled("poke", go("b")))
                    .state("b", s -> s.steps("x").then(go("done")))
                    .finalState("done", Outcome.COMPLETED)
                    .build();

            refused("Step x was added in state z; it cannot be added again in b",
                    () -> twice.evaluate(CTX, inState("a", step("x", "z", COMPLETED)), signaled("poke")));
        }

        @Test
        void asksAWhenWithTheLegsTheInitialTransitionWrote() {
            var funding = define()
                    .initial(List.of("accepted"), (ctx, input) -> {
                        ctx.builder().add(Section.LIFECYCLE_LEGS, TYPE,
                                new LegInput().name("fund").transactionUrn(input.transaction().getUrn()));
                        return go("accepted");
                    })
                    .state("accepted", s -> s
                            .step("mint", input -> input.updatedTransaction().legs().contains("fund"))
                            .then(go("done")))
                    .finalState("done", Outcome.COMPLETED)
                    .build();

            var result = funding.evaluate(CTX, record(), event("transaction-created"));

            assertEquals("accepted", to(result));
            assertEquals(json("['mint']"), infoOf(result).get("plannedSteps"));
        }

        @Test
        void refusesAnInitialTransitionThatDoesNotGoToOneOfItsStates() {
            var strays = base().initial(List.of("received"), (ctx, input) -> go("accepted")).build();
            var nowhere = base().initial(List.of("received"), (ctx, input) -> null).build();

            refused("The initial transition must go to one of received",
                    () -> strays.evaluate(CTX, record(), event("transaction-created")));
            refused("The initial transition must go to one of received",
                    () -> nowhere.evaluate(CTX, record(), event("transaction-created")));
        }

        @Test
        void ignoresEveryOtherEventForATransactionWithNoState() {
            assertTrue(machine.evaluate(CTX, record(), outcome("check")).isEmpty());
        }

        @Test
        void ignoresATransactionCreatedEventOnceTheTransactionHasAState() {
            assertTrue(machine.evaluate(CTX, inState("received"), event("transaction-created")).isEmpty());
        }

        @Test
        void addsTheNextChosenStepWhenOneCompletesWithoutMovingTheTransaction() {
            var tx = planned("accepted", "fund,move,report", step("fund", "accepted", COMPLETED));

            var result = machine.evaluate(CTX, tx, outcome("fund"));

            assertEquals("accepted", result.orElseThrow().from());
            assertEquals("accepted", to(result));
            assertEquals(List.of("move"), stepsOf(result));
            assertEquals(List.of(), movesOf(result));
            assertFalse(result.orElseThrow().body().json().path("lifecycle").has("transactions"));
        }

        @Test
        void runsThenAfterTheLastChosenStepAndEntersTheStateItGoesTo() {
            var tx = planned("received", "check", "start", step("check", "received", COMPLETED));

            var result = machine.evaluate(CTX, tx, outcome("check"));

            assertEquals(json("{'amount': '10'}"), labelsOf(result));
            assertEquals("received", movesOf(result).get(0).get("from").asText());
            assertEquals(json("{'path': 'then', 'plannedSteps': ['fund', 'move', 'report'], 'expectedStates': ['completed']}"),
                    infoOf(result));
            assertEquals(json("[{'name': 'fund', 'transactionUrn': '%s', 'labels': {'state': 'accepted'}}]".formatted(TX)),
                    result.orElseThrow().body().json().at("/lifecycle/steps/0/items"));
        }

        @Test
        void asksEachStepsWhenOnceOnEntryWithTheUpdatedTransactionTheStateItLeftAndTheStatesLeft() {
            var seen = new ArrayList<WhenInput>();
            var watched = base(s -> s
                    .step("fund", input -> {
                        seen.add(input);
                        return false;
                    })
                    .steps("move")
                    .then(go("completed"))).build();
            var tx = planned("received", "check", step("check", "received", COMPLETED));

            var result = watched.evaluate(CTX, tx, outcome("check"));

            assertEquals(1, seen.size());
            assertSame(tx, seen.get(0).transaction());
            assertEquals(new TransactionView(Map.of("amount", "10"), List.of()), seen.get(0).updatedTransaction());
            assertEquals("received", seen.get(0).from());
            assertEquals(List.of("received"), seen.get(0).previousStates());
            assertEquals(json("['move']"), infoOf(result).get("plannedSteps"));
            assertEquals(List.of("move"), stepsOf(result));
        }

        @Test
        void givesAWhenTheStatesLeftBeforeThisEvaluationToo() {
            var seen = new ArrayList<WhenInput>();
            var watched = base(s -> s.step("fund", input -> seen.add(input)).then(go("completed"))).build();

            watched.evaluate(CTX, planned("received", "check", "start", step("check", "received", COMPLETED)),
                    outcome("check"));

            assertEquals(List.of("start", "received"), seen.get(0).previousStates());
        }

        @Test
        void passesThroughAStateWithNoChosenStepRunningItsThenOnEntry() {
            var check = planned("received", "check", step("check", "received", COMPLETED));
            assertEquals("accepted", to(machine.evaluate(CTX, check, outcome("check"))));
            var skipping = base(s -> s.step("fund", input -> false).then(go("completed"))).build();

            var passed = skipping.evaluate(CTX, check, outcome("check"));

            assertEquals("received", passed.orElseThrow().from());
            assertEquals("completed", to(passed));
            var causation = TX + ":event=step-outcome.check";
            assertEquals(List.of(json("""
                    {'name': 'step-outcome.check.accepted', 'transactionUrn': '%s', 'from': 'received', 'to': 'accepted',
                     'causationUrn': '%s', 'info': {'path': 'then', 'plannedSteps': [], 'expectedStates': ['completed']}}
                    """.formatted(TX, causation)), json("""
                    {'name': 'step-outcome.check.completed', 'transactionUrn': '%s', 'from': 'accepted', 'to': 'completed',
                     'causationUrn': '%s', 'info': {'path': 'then', 'plannedSteps': [], 'expectedStates': []}}
                    """.formatted(TX, causation))), movesOf(passed));
            assertEquals(1, passed.orElseThrow().body().json().at("/lifecycle/transactions/0/items").size());
            assertEquals(json("{'amount': '10'}"), labelsOf(passed));
            assertEquals("completed", outcomesOf(passed).get(0).get("status").asText());
            assertEquals(List.of(), stepsOf(passed));
        }

        @Test
        void refusesARunOfStatesPassedThroughThatNeverStops() {
            var looping = define()
                    .initial(go("a"))
                    .state("a", s -> s.step("x", input -> false).then(go("b")))
                    .state("b", s -> s.step("y", input -> false).then(go("a")))
                    .build();

            refused("passed through more states than the machine has",
                    () -> looping.evaluate(CTX, record(), event("transaction-created")));
        }

        @Test
        void refusesAStateTransitionWhoseInfoTheMachineDidNotWrite() {
            var tx = planned("received", "check", step("check", "received", COMPLETED));
            tx.getStateTransitions().get(0).info(Map.of("path", "initial"));

            assertThrows(StateMachineException.class, () -> machine.evaluate(CTX, tx, outcome("check")));
        }

        @Test
        void advancesOnlyOnTheCompletedOutcomeOfAStepChosenInTheCurrentState() {
            assertTrue(machine.evaluate(CTX, planned("accepted", "fund,move,report", step("check", "received", COMPLETED)),
                    outcome("check")).isEmpty());
            assertTrue(machine.evaluate(CTX, planned("accepted", "move,report", step("fund", "accepted", COMPLETED)),
                    outcome("fund")).isEmpty());
            assertEquals("failed", to(machine.evaluate(CTX,
                    planned("accepted", "fund,move,report", step("fund", "accepted", FAILED)), outcome("fund"))));
        }

        @Test
        void runsAStatesTransitionOnItsOwnStepsCompletionBeforeAdvancingUnlessItMoves() {
            class Reacting {
                StateMachine<Void> to(Next result) {
                    return define()
                            .initial(go("a"))
                            .state("a", s -> s
                                    .steps("x", "y")
                                    .then(go("done"))
                                    .onStepOutcome("x", Transition.to(List.of("other"), (ctx, input) -> result)))
                            .finalState("done", Outcome.COMPLETED)
                            .finalState("other", Outcome.FAILED)
                            .build();
                }
            }
            var tx = planned("a", "x,y", step("x", "a", COMPLETED));

            assertEquals(List.of("y"), stepsOf(new Reacting().to(stay()).evaluate(CTX, tx, outcome("x"))));
            var moved = new Reacting().to(go("other")).evaluate(CTX, tx, outcome("x"));
            assertEquals("other", to(moved));
            assertEquals(List.of(), stepsOf(moved));
        }

        @Test
        void writesEachStepAsPrepareStepReturnsIt() {
            var seen = new ArrayList<StateMachine.PrepareStepInput>();
            var prepared = base().prepareStep((step, input) -> {
                seen.add(input);
                return step.withLabels(Map.of("order", "1"));
            }).build();
            var tx = planned("accepted", "fund,move,report", step("fund", "accepted", COMPLETED));

            var result = prepared.evaluate(CTX, tx, outcome("fund"));

            assertEquals(List.of(new StateMachine.PrepareStepInput(tx, "accepted",
                    new TransactionView(Map.of(), List.of()))), seen);
            assertEquals(json("{'order': '1', 'state': 'accepted'}"),
                    result.orElseThrow().body().json().at("/lifecycle/steps/0/items/0/labels"));
        }

        @Test
        void preparesAStepWhenItIsAddedFromEarlierStepsAndReadsThenAppliesPrepareStep() {
            var prepared = define()
                    .initial(go("accepted"))
                    .state("accepted", s -> s
                            .steps("fund")
                            .step("move", (ctx, input) -> {
                                var assets = ctx.subledger().bulkQuery(new BulkQuery()).pages(Section.REGISTRY_ASSETS);
                                var fund = StateMachine.stepOf(input.transaction(), input.event()).orElseThrow();
                                return new StepData(Map.of("assets", String.valueOf(assets.get(0).count())),
                                        Map.of("from", fund.getOutcome().getInfo()));
                            })
                            .then(go("done")))
                    .finalState("done", Outcome.COMPLETED)
                    .prepareStep((step, input) -> {
                        var labels = new java.util.HashMap<>(step.labels());
                        labels.put("order", "2");
                        return step.withLabels(labels);
                    })
                    .build();
            var fund = step("fund", "accepted", COMPLETED).outcome(new StepOutcome().info(Map.of("wallet", "0x1")));
            var reads = new EvaluationContext<Void>(null,
                    query -> new BulkQueryResult(json("{'registry': {'assets': {'count': 3, 'items': []}}}")));

            var result = prepared.evaluate(reads, planned("accepted", "fund,move", fund), outcome("fund"));

            assertEquals(json("""
                    {'name': 'move', 'transactionUrn': '%s', 'labels': {'assets': '3', 'order': '2', 'state': 'accepted'},
                     'info': {'from': {'wallet': '0x1'}}}""".formatted(TX)),
                    result.orElseThrow().body().json().at("/lifecycle/steps/0/items/0"));
        }

        @Test
        void refusesAPrepareStepThatRenamesTheStep() {
            var renamed = base().prepareStep((step, input) -> new NewStep("other", null, null)).build();

            refused("prepareStep renamed step check to other",
                    () -> renamed.evaluate(CTX, record(), event("transaction-created")));
        }

        @Test
        void concludesTheTransactionOnEnteringAFinalStateFailedWithTheMovesError() {
            var done = machine.evaluate(CTX,
                    planned("accepted", "move,report", "received", step("report", "accepted", COMPLETED)),
                    outcome("report"));

            assertTrue(labelsOf(done).isMissingNode());
            assertEquals(json("{'path': 'then', 'plannedSteps': [], 'expectedStates': []}"), infoOf(done));
            assertEquals(List.of(json("{'transactionUrn': '%s', 'status': 'completed', 'causationUrn': '%s:event=step-outcome.report'}"
                    .formatted(TX, TX))), outcomesOf(done));

            var failed = machine.evaluate(CTX, planned("accepted", "move,report", step("move", "accepted", FAILED)),
                    outcome("move"));

            assertEquals(List.of(json("""
                    {'transactionUrn': '%s', 'status': 'failed', 'causationUrn': '%s:event=step-outcome.move',
                     'error': 'E|boom'}""".formatted(TX, TX))), outcomesOf(failed));
            assertEquals("stepFailed.*", infoOf(failed).get("path").asText());
        }

        @Test
        void concludesTheTransactionWithTheOutcomeTheMoveGives() {
            var caused = define()
                    .initial(go("a"))
                    .state("a", s -> s.onConditionSignaled("poke", go("done",
                            new TransactionOutcomeInput().causationUrn("urn:x").info(Map.of("n", 1)))))
                    .finalState("done", Outcome.COMPLETED)
                    .build();

            var result = caused.evaluate(CTX, inState("a"), signaled("poke"));

            assertEquals(List.of(json("{'transactionUrn': '%s', 'status': 'completed', 'causationUrn': 'urn:x', 'info': {'n': 1}}"
                    .formatted(TX))), outcomesOf(result));
        }

        @Test
        void givesTheThenOfAStateItPassesThroughTheLabelsWrittenBeforeIt() {
            var passing = define()
                    .initial(go("a"))
                    .state("a", s -> s.onConditionSignaled("poke", Transition.to(List.of("b"), (ctx, input) -> {
                        ctx.builder().add(Section.LIFECYCLE_TRANSACTIONS, TYPE, new TransactionInput()
                                .name(input.transaction().getName()).labels(Map.of("why", "E|why")));
                        return go("b");
                    })))
                    .state("b", s -> s
                            .step("x", input -> false)
                            .then(Transition.to(List.of("failed"), (ctx, input) -> go("failed",
                                    new TransactionOutcomeInput().error(input.updatedTransaction().labels().get("why"))))))
                    .finalState("failed", Outcome.FAILED)
                    .build();

            var result = passing.evaluate(CTX, inState("a"), signaled("poke"));

            assertEquals(List.of(json("""
                    {'transactionUrn': '%s', 'status': 'failed', 'causationUrn': '%s:event=condition-signaled.poke.1',
                     'error': 'E|why'}""".formatted(TX, TX))), outcomesOf(result));
        }

        @Test
        void refusesAnOutcomeOnAMoveToAStateThatIsNotFinal() {
            var early = define()
                    .initial(go("a"))
                    .state("a", s -> s.onConditionSignaled("poke", go("b", new TransactionOutcomeInput().error("E|early"))))
                    .state("b", s -> s.onConditionSignaled("poke", go("done")))
                    .finalState("done", Outcome.COMPLETED)
                    .build();

            refused("The move to b gives an outcome, and b is not a final state",
                    () -> early.evaluate(CTX, inState("a"), signaled("poke")));
        }

        @Test
        void refusesATransitionThatGoesOutsideItsTo() {
            var then = define()
                    .initial(go("a"))
                    .state("a", s -> s.steps("x").then(Transition.to(List.of("b"), (ctx, input) -> go("c"))))
                    .finalState("b", Outcome.COMPLETED)
                    .finalState("c", Outcome.COMPLETED)
                    .build();
            var signaled = define()
                    .initial(go("a"))
                    .state("a", s -> s.onConditionSignaled("poke", Transition.to(List.of("b"), (ctx, input) -> go("c"))))
                    .finalState("b", Outcome.COMPLETED)
                    .finalState("c", Outcome.COMPLETED)
                    .build();

            refused("State a then: went to c, which is not in its to: b",
                    () -> then.evaluate(CTX, planned("a", "x", step("x", "a", COMPLETED)), outcome("x")));
            refused("State a conditionSignaled.poke: went to c, which is not in its to: b",
                    () -> signaled.evaluate(CTX, inState("a"), signaled("poke")));
        }

        @Test
        void refusesATransitionThatReturnsNothing() {
            var silent = define()
                    .initial(go("a"))
                    .state("a", s -> s.onConditionSignaled("poke", Transition.to(List.of(), (ctx, input) -> null)))
                    .build();

            refused("State a conditionSignaled.poke: returned nothing",
                    () -> silent.evaluate(CTX, inState("a"), signaled("poke")));
        }

        @Test
        void writesNothingForAnUnmatchedEventOrAStayThatAddedNothing() {
            assertTrue(machine.evaluate(CTX, inState("received"), event("leg-added.main")).isEmpty());
            assertTrue(machine.evaluate(CTX, inState("received"), signaled("hold")).isEmpty());
        }

        @Test
        void writesWhatAStayAdded() {
            var noting = define()
                    .initial(go("a"))
                    .state("a", s -> s.onConditionSignaled("poke", Transition.staying((ctx, input) -> {
                        ctx.builder().add(Section.LIFECYCLE_TRANSACTIONS, TYPE, new TransactionInput()
                                .name(input.transaction().getName()).labels(Map.of("poked", "yes")));
                        return stay();
                    })))
                    .build();

            var result = noting.evaluate(CTX, inState("a"), signaled("poke"));

            assertEquals("a", result.orElseThrow().from());
            assertEquals("a", to(result));
            assertEquals(json("{'poked': 'yes'}"), labelsOf(result));
            assertEquals(List.of(), movesOf(result));
        }

        @Test
        void doesNothingForATransactionInAStateTheMachineDoesNotDefine() {
            assertTrue(machine.evaluate(CTX, inState("ready"), outcome("check")).isEmpty());
        }

        @Test
        void usesTheMachinesExpectedStatesWhenItGivesThem() {
            var custom = base().expectedStates(input -> List.of("after-" + input.state())).build();

            var result = custom.evaluate(CTX, record(), event("transaction-created"));

            assertEquals("received", to(result));
            assertEquals(json("['after-received']"), infoOf(result).get("expectedStates"));
        }

        @Test
        void handlesEveryTransactionsCreationItsDeclaredStepsOutcomesAndTheSignalsItsTransitionsMatch() {
            assertTrue(machine.handles(event("transaction-created")));
            assertTrue(machine.handles(outcome("report")));
            assertTrue(machine.handles(signaled("hold")));
            assertFalse(machine.handles(signaled("other")));
            assertFalse(machine.handles(outcome("other")));
            assertFalse(machine.handles(event("step-added.report")));
            assertFalse(machine.handles(event("condition-signaled.hold")));
            assertFalse(machine.handles(event("something-new.report")));
        }
    }

    @Nested
    class Helpers {

        @Test
        void concludeStepWritesTheStepsOutcomeCausedByTheEventUnlessTheOutcomeNamesItsCause() {
            var builder = BulkUpsertBuilder.detached(SectionSettings.of(UpdateStrategy.CREATE_OR_IGNORE));
            var ctx = new TransitionContext<Void>(null, CTX.subledger(), builder, null);
            var event = event("condition-signaled.x.1");

            StateMachine.concludeStep(ctx, inState("a"), event, "x", new StepOutcomeInput()
                    .status(StepOutcomeInput.StatusEnum.COMPLETED).info(Map.of("hash", "0x1")));
            StateMachine.concludeStep(ctx, inState("a"), event, "y", new StepOutcomeInput()
                    .status(StepOutcomeInput.StatusEnum.FAILED).error("E|bad").causationUrn("urn:c"));

            assertEquals(json("""
                    [{'causationUrn': '%s:event=condition-signaled.x.1', 'status': 'completed', 'info': {'hash': '0x1'},
                      'stepUrn': '%s:step=x'},
                     {'causationUrn': 'urn:c', 'status': 'failed', 'error': 'E|bad', 'stepUrn': '%s:step=y'}]
                    """.formatted(TX, TX, TX)), builder.toBulkUpsert().json().at("/lifecycle/stepOutcomes/0/items"));
        }

        @Test
        void conditionOfFindsTheConditionAConditionSignaledEventNamesByItsSubject() {
            var condition = new Condition().urn(TX + ":condition=c").name("c").transactionTypeUrn(TYPE)
                    .transactionUrn(TX).waitKey("w1");
            var tx = record().conditions(List.of(condition));

            assertEquals("w1", StateMachine.conditionOf(tx, event("condition-signaled.c.7", condition.getUrn())).getWaitKey());
            refused("names no condition of " + TX, () -> StateMachine.conditionOf(tx, signaled("other")));
        }

        @Test
        void stepUrnNamesAStepOfTheTransaction() {
            assertEquals(TX + ":step=settle", StateMachine.stepUrn(record(), "settle"));
        }
    }
}
