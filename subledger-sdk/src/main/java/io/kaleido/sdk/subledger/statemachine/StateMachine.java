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
import io.kaleido.sdk.subledger.LabelStrategy;
import io.kaleido.sdk.subledger.Section;
import io.kaleido.sdk.subledger.SectionSettings;
import io.kaleido.sdk.subledger.UpdateStrategy;
import io.kaleido.sdk.subledger.model.Condition;
import io.kaleido.sdk.subledger.model.Event;
import io.kaleido.sdk.subledger.model.Signal;
import io.kaleido.sdk.subledger.model.StateTransitionInput;
import io.kaleido.sdk.subledger.model.Step;
import io.kaleido.sdk.subledger.model.StepInput;
import io.kaleido.sdk.subledger.model.StepOutcomeInput;
import io.kaleido.sdk.subledger.model.Transaction;
import io.kaleido.sdk.subledger.model.TransactionOutcomeInput;
import io.kaleido.sdk.subledger.statemachine.Next.Go;
import io.kaleido.sdk.subledger.statemachine.StepDef.PrepareFn;
import io.kaleido.sdk.subledger.statemachine.StepDef.PrepareInput;
import io.kaleido.sdk.subledger.statemachine.StepDef.StepData;
import io.kaleido.sdk.subledger.statemachine.StepDef.WhenFn;
import io.kaleido.sdk.subledger.statemachine.StepDef.WhenInput;
import io.kaleido.sdk.subledger.statemachine.Transition.InitialFn;
import io.kaleido.sdk.subledger.statemachine.Transition.TransitionFn;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * The state machine for one transaction type, driven by its lifecycle events. A transaction's
 * state is the one its last state transition went to; the machine holds nothing between events.
 *
 * <pre>{@code
 * import static io.kaleido.sdk.subledger.statemachine.Next.go;
 *
 * StateMachine<Void> payment = StateMachine.<Void>define()
 *         .initial(go("accepted"))
 *         .state("accepted", s -> s.steps("reserve", "settle").then(go("settled")))
 *         .finalState("settled", Outcome.COMPLETED)
 *         .finalState("failed", Outcome.FAILED)
 *         .onStepFailed(StateMachine.ANY_STEP, go("failed"))
 *         .build();
 * }</pre>
 *
 * <p>A transaction's first evaluation, on its {@code transaction-created} event, takes the
 * initial transition into its first state. For each later event, the transitions of the current
 * state are tried in order, then the machine's own. The first that does not pass handles the
 * event: it adds the rows to write, and moves the transaction or stays. A transaction in a final
 * state handles no events.
 *
 * <p>Entering a state records it with the states expected to follow, and chooses its steps
 * through their {@code when}s. The chosen steps run one at a time, in order: each is added when
 * the one before it completes. After the last, or on entry when none is chosen, the state's
 * {@code then} runs. Entering a final state concludes the transaction.
 *
 * <p>{@link #evaluate} writes nothing: it returns the rows for the caller to write in one bulk
 * upsert, as {@link StateMachines#handleEvents} does. The machine relies on its host to deliver
 * each transaction's events in order, one at a time, and to deliver an event again when its
 * write did not land.
 *
 * <p>A machine is immutable and can be shared between threads; the functions it is given must
 * be safe to call from any of them.
 *
 * @param <C> the type of the handler's config, {@code Void} when the machine needs none
 */
public final class StateMachine<C> {

    /** The step label that holds the state the step was added in. */
    public static final String STEP_STATE_LABEL = "state";

    /** The key that stands for any step in {@code onStepFailed} and {@code onStepOutcome}. */
    public static final String ANY_STEP = "*";

    private static final Logger log = LoggerFactory.getLogger(StateMachine.class);

    /** The name of a state's {@code then} transition in errors and the diagram. */
    private static final String THEN = "then";
    private static final String INITIAL = "initial";
    private static final String CONDITION_SIGNALED = "conditionSignaled";
    private static final String STEP_FAILED = "stepFailed";
    private static final String STEP_OUTCOME = "stepOutcome";

    private static final SectionSettings TRANSITION_DEFAULTS =
            SectionSettings.of(UpdateStrategy.CREATE_OR_IGNORE, LabelStrategy.CREATE_OR_UPDATE);
    private static final SectionSettings KEEP_STEP_LABELS =
            SectionSettings.NONE.withLabelStrategy(LabelStrategy.CREATE_OR_IGNORE);

    // ── Options ──

    /** Predicts the states a transaction is expected to pass through after entering a state. */
    @FunctionalInterface
    public interface ExpectedStatesFn<C> {
        List<String> expectedStates(ExpectedStatesInput<C> input);
    }

    /**
     * The input to {@link Builder#expectedStates}.
     *
     * @param machine            the machine
     * @param state              the state entered
     * @param transaction        the transaction as it was before the event's evaluation
     * @param updatedTransaction the transaction as this evaluation has updated it so far
     */
    public record ExpectedStatesInput<C>(StateMachine<C> machine, String state, Transaction transaction,
                                         TransactionView updatedTransaction) {
    }

    /** Adds labels or info to a step before the machine writes it. It cannot rename the step. */
    @FunctionalInterface
    public interface PrepareStepFn {
        NewStep prepareStep(NewStep step, PrepareStepInput input);
    }

    /**
     * The input to {@link Builder#prepareStep}.
     *
     * @param transaction        the transaction as it was before the event's evaluation
     * @param state              the state the step is added in
     * @param updatedTransaction the transaction as this evaluation has updated it so far
     */
    public record PrepareStepInput(Transaction transaction, String state, TransactionView updatedTransaction) {
    }

    // ── The definition, as the machine holds it ──

    /** A transition of the definition, with the path that names it in errors and the diagram. */
    private record Keyed<C>(String path, List<String> to, TransitionFn<C> run) {
        static <C> Keyed<C> of(String path, Transition<C> transition) {
            return new Keyed<>(path, transition.to(), transition.run());
        }
    }

    /** The transitions of a state or of the machine, by the condition or step each is for. */
    private record Transitions<C>(Map<String, Keyed<C>> conditionSignaled, Map<String, Keyed<C>> stepFailed,
                                  Map<String, Keyed<C>> stepOutcome) {
        List<Keyed<C>> every() {
            var all = new ArrayList<Keyed<C>>(conditionSignaled.values());
            all.addAll(stepFailed.values());
            all.addAll(stepOutcome.values());
            return all;
        }
    }

    /** A state that is not final. */
    private record SimpleState<C>(List<StepDef<C>> steps, Keyed<C> then, Transitions<C> on) {
        List<String> stepNames() {
            return steps.stream().map(StepDef::name).toList();
        }

        List<Keyed<C>> thenAndOn() {
            var all = new ArrayList<Keyed<C>>();
            if (then != null) {
                all.add(then);
            }
            all.addAll(on.every());
            return all;
        }
    }

    private final List<String> initialTo;
    private final InitialFn<C> initialRun;
    /** Every state, simple and final, in the order declared. */
    private final List<String> declared;
    private final Map<String, SimpleState<C>> byState;
    /** How each final state concludes a transaction. */
    private final Map<String, Outcome> finalOutcome;
    /** The machine's own transitions, which apply in every non-final state. */
    private final Transitions<C> anyState;
    private final Set<String> declaredSteps;
    private final Predicate<Transaction> transactionFilter;
    private final ExpectedStatesFn<C> expectedStates;
    private final PrepareStepFn prepareStep;

    private StateMachine(Builder<C> builder) {
        if (builder.initialRun == null) {
            throw new IllegalArgumentException("The machine has no initial transition");
        }
        this.initialTo = builder.initialTo;
        this.initialRun = builder.initialRun;
        this.declared = List.copyOf(builder.states.keySet());
        var simple = new LinkedHashMap<String, SimpleState<C>>();
        var finals = new LinkedHashMap<String, Outcome>();
        builder.states.forEach((name, state) -> {
            if (state instanceof Outcome outcome) {
                finals.put(name, outcome);
            } else {
                simple.put(name, ((StateBuilder<C>) state).build());
            }
        });
        this.byState = simple;
        this.finalOutcome = finals;
        this.anyState = builder.transitions();
        var steps = new LinkedHashSet<String>();
        simple.values().forEach(state -> steps.addAll(state.stepNames()));
        this.declaredSteps = steps;
        this.transactionFilter = builder.transactionFilter;
        this.expectedStates = builder.expectedStates;
        this.prepareStep = builder.prepareStep;
        validate();
    }

    /** Starts the definition of a machine. */
    public static <C> Builder<C> define() {
        return new Builder<>();
    }

    /**
     * Defines a machine in one nested expression, in the shape of the machine: its states in a
     * {@code states} block, and its transitions in an {@code on} block.
     *
     * <pre>{@code
     * StateMachine<Void> payment = StateMachine.define(machine -> machine
     *         .initial(go("accepted"))
     *         .states(states -> states
     *                 .state("accepted", state -> state
     *                         .steps("reserve", "settle")
     *                         .then(go("settled")))
     *                 .finalState("settled", Outcome.COMPLETED)
     *                 .finalState("failed", Outcome.FAILED))
     *         .on(on -> on
     *                 .stepFailed(StateMachine.ANY_STEP, go("failed"))));
     * }</pre>
     *
     * @throws IllegalArgumentException when the definition is not valid
     */
    public static <C> StateMachine<C> define(Consumer<Builder<C>> definition) {
        Builder<C> builder = new Builder<>();
        definition.accept(builder);
        return builder.build();
    }

    /**
     * Throws when the initial transition goes to no state or to an unknown one, a state has
     * steps without a {@code then} or a {@code then} without steps, a state declares a step
     * twice, a transition is keyed by a name it can never match, or a transition goes to an
     * unknown state.
     */
    private void validate() {
        var known = new HashSet<>(declared);
        if (initialTo.isEmpty()) {
            throw new IllegalArgumentException("The initial transition goes to no state");
        }
        var unknown = initialTo.stream().filter(target -> !known.contains(target)).toList();
        if (!unknown.isEmpty()) {
            throw new IllegalArgumentException("The initial transition goes to unknown state "
                    + String.join(", ", unknown));
        }
        byState.forEach((state, def) -> {
            var steps = def.stepNames();
            if (!steps.isEmpty() && def.then() == null) {
                throw new IllegalArgumentException("State " + state + " has steps and no then");
            }
            if (steps.isEmpty() && def.then() != null) {
                throw new IllegalArgumentException("State " + state + " has a then and no steps");
            }
            if (new HashSet<>(steps).size() != steps.size()) {
                throw new IllegalArgumentException("State " + state + " declares a step twice");
            }
            checkConditionNames("State " + state, def.on());
            for (var step : def.on().stepFailed().keySet()) {
                if (!step.equals(ANY_STEP) && !steps.contains(step)) {
                    throw new IllegalArgumentException("State " + state + " stepFailed." + step
                            + ": not a step of " + state);
                }
            }
            for (var step : def.on().stepOutcome().keySet()) {
                if (!step.equals(ANY_STEP) && !declaredSteps.contains(step)) {
                    throw new IllegalArgumentException("State " + state + " stepOutcome." + step
                            + ": not a step of the machine");
                }
            }
            checkTransitions("State " + state, def.thenAndOn(), known);
        });
        checkConditionNames("The machine's", anyState);
        for (var step : anyState.stepFailed().keySet()) {
            if (!step.equals(ANY_STEP) && !declaredSteps.contains(step)) {
                throw new IllegalArgumentException("The machine's stepFailed." + step + ": not a step of the machine");
            }
        }
        checkTransitions("The machine's", anyState.every(), known);
    }

    /** Throws when a transition on a signal is keyed by an empty condition name or one that holds {@code *}. */
    private static <C> void checkConditionNames(String owner, Transitions<C> transitions) {
        for (var condition : transitions.conditionSignaled().keySet()) {
            if (condition.isEmpty() || condition.contains(ANY_STEP)) {
                throw new IllegalArgumentException(owner + " conditionSignaled: invalid condition name " + condition);
            }
        }
    }

    /** Throws when a transition goes to a state the machine does not know. */
    private static <C> void checkTransitions(String owner, List<Keyed<C>> transitions, Set<String> known) {
        for (var transition : transitions) {
            var unknown = transition.to().stream().filter(target -> !known.contains(target)).toList();
            if (!unknown.isEmpty()) {
                throw new IllegalArgumentException(owner + " " + transition.path() + ": goes to unknown state "
                        + String.join(", ", unknown));
            }
        }
    }

    // ── Reading the definition ──

    /** Every state, simple and final, in the order declared. */
    public List<String> states() {
        return declared;
    }

    /** The names of the steps a state declares, in order; none for a final or unknown state. */
    public List<String> stepsOf(String state) {
        var def = byState.get(state);
        return def == null ? List.of() : def.stepNames();
    }

    /** How a final state concludes a transaction; empty for any other state. */
    public Optional<Outcome> finalOutcome(String state) {
        return Optional.ofNullable(finalOutcome.get(state));
    }

    /** Whether the machine drives a transaction, for hosts that run several machines. */
    public boolean accepts(Transaction transaction) {
        return transactionFilter == null || transactionFilter.test(transaction);
    }

    /** The states reachable from {@code state} through the transitions' {@code to} lists, excluding {@code state} itself. */
    public Set<String> reachableStates(String state) {
        var reached = new LinkedHashSet<String>();
        var queue = new ArrayDeque<String>();
        queue.add(state);
        while (!queue.isEmpty()) {
            for (var next : successorsOf(queue.remove())) {
                if (!next.equals(state) && reached.add(next)) {
                    queue.add(next);
                }
            }
        }
        return reached;
    }

    /**
     * Whether a completed final state is reachable from {@code state}. A state in {@code ignore}
     * never counts as a way to complete, nor does any path through it.
     */
    public boolean canComplete(String state, String... ignore) {
        return completableStates(Arrays.asList(ignore)).contains(state);
    }

    /**
     * Lists the states a transaction in {@code state} is expected to pass through, in declared
     * order: from a state that can complete, the reachable states that can also complete; from
     * one that cannot, the reachable states that cannot.
     *
     * @param ignore states that never count as a way to complete, nor does any path through them
     */
    public List<String> findExpectedStates(String state, String... ignore) {
        var completable = completableStates(Arrays.asList(ignore));
        var reached = reachableStates(state);
        var completes = completable.contains(state);
        return declared.stream().filter(s -> reached.contains(s) && completable.contains(s) == completes).toList();
    }

    /** The states from which a completed final state is reachable, never through one in {@code ignore}. */
    private Set<String> completableStates(List<String> ignore) {
        var completable = new HashSet<String>();
        finalOutcome.forEach((state, outcome) -> {
            if (outcome == Outcome.COMPLETED) {
                completable.add(state);
            }
        });
        var grew = true;
        while (grew) {
            grew = false;
            for (var state : declared) {
                if (!completable.contains(state) && !ignore.contains(state)
                        && successorsOf(state).stream().anyMatch(completable::contains)) {
                    completable.add(state);
                    grew = true;
                }
            }
        }
        return completable;
    }

    /** The possible targets of a state's transitions, including {@code then} and the machine's. */
    private List<String> successorsOf(String state) {
        var def = byState.get(state);
        if (def == null) {
            return List.of();
        }
        var steps = def.stepNames();
        var transitions = new ArrayList<>(def.thenAndOn());
        transitions.addAll(anyState.conditionSignaled().values());
        anyState.stepFailed().forEach((step, transition) -> {
            if (step.equals(ANY_STEP) ? !steps.isEmpty() : steps.contains(step)) {
                transitions.add(transition);
            }
        });
        return transitions.stream().flatMap(transition -> transition.to().stream()).toList();
    }

    // ── Evaluation ──

    /**
     * Whether the machine may act on the given event: a transaction's creation, the outcome of
     * a step a state declares, or a signal for a condition a transition names.
     */
    public boolean handles(Event event) {
        if (event.getEventType() == null) {
            return false;
        }
        return switch (event.getEventType()) {
            case TRANSACTION_CREATED -> true;
            case STEP_OUTCOME -> declaredSteps.contains(subjectNameOf(event));
            case CONDITION_SIGNALED -> {
                var condition = subjectNameOf(event);
                yield anyState.conditionSignaled().containsKey(condition) || byState.values().stream()
                        .anyMatch(state -> state.on().conditionSignaled().containsKey(condition));
            }
            default -> false;
        };
    }

    /** As {@link #evaluate(EvaluationContext, Transaction, Event, Signal)}, without a signal. */
    public Optional<EvaluationResult> evaluate(EvaluationContext<C> ctx, Transaction transaction, Event event) {
        return evaluate(ctx, transaction, event, null);
    }

    /**
     * Evaluates an event for its transaction: the transition that handles it, then the next of
     * the state's steps when the event completes one, and on a move, the entry into the state
     * the transaction ends in, as one body. An active transaction with no state takes the initial
     * transition on its {@code transaction-created} event, and ignores every other event.
     *
     * @param transaction the transaction with its children, as read for this event
     * @param signal      for a {@code condition-signaled} event, the signal that met the condition; may be null
     * @return the rows to write, or empty when the event changes nothing
     * @throws StateMachineException when a transition breaks what the definition declares
     */
    public Optional<EvaluationResult> evaluate(EvaluationContext<C> ctx, Transaction transaction, Event event,
            Signal signal) {
        var recorded = transaction.getState();
        if (recorded == null) {
            return event.getEventType() == Event.EventTypeEnum.TRANSACTION_CREATED
                    && transaction.getStatus() == Transaction.StatusEnum.ACTIVE
                    ? Optional.of(start(ctx, transaction, event))
                    : Optional.empty();
        }
        if (finalOutcome.containsKey(recorded)) {
            return Optional.empty(); // no transition from final states
        }
        if (!byState.containsKey(recorded)) {
            log.warn("{} is in state {}, which the machine does not define", transaction.getUrn(), recorded);
            return Optional.empty();
        }
        var input = new ReadInput(transaction, recorded, event, signal);
        var handled = transition(ctx, input);
        var builder = handled.builder();
        var after = handled.ran().movesFrom(recorded) ? handled.ran() : advance(ctx, builder, input);
        if (after == null || !after.movesFrom(recorded)) {
            return builder.hasUpdates()
                    ? Optional.of(new EvaluationResult(recorded, recorded, builder.toBulkUpsert()))
                    : Optional.empty();
        }
        var to = enter(ctx, builder, input, after);
        return Optional.of(new EvaluationResult(recorded, to, builder.toBulkUpsert()));
    }

    /** A transition's input as read, before the machine adds the updated transaction. */
    private record ReadInput(Transaction transaction, String state, Event event, Signal signal) {
    }

    /** What a transition returned, with the state it ran in and its path. */
    private record Ran(Next next, String from, String path) {
        /** Whether it is a move to a state other than {@code state}. */
        boolean movesFrom(String state) {
            return next instanceof Go go && !go.state().equals(state);
        }
    }

    private record Handled(BulkUpsertBuilder builder, Ran ran) {
    }

    /** Takes the initial transition, and enters the state it goes to. */
    private EvaluationResult start(EvaluationContext<C> ctx, Transaction transaction, Event event) {
        var builder = transitionBuilder();
        var next = initialRun.run(new TransitionContext<>(ctx.config(), ctx.subledger(), builder, this),
                new InitialInput(transaction, event));
        if (next == null || !initialTo.contains(next.state())) {
            throw new StateMachineException("The initial transition must go to one of "
                    + String.join(", ", initialTo) + "; returned " + next);
        }
        var to = enter(ctx, builder, new ReadInput(transaction, next.state(), event, null),
                new Ran(next, null, INITIAL));
        return new EvaluationResult(null, to, builder.toBulkUpsert());
    }

    /**
     * Runs the transitions that match the event, each with a fresh builder, until one handles it
     * (does not pass): the state's own, then the machine's. Returns that transition's builder
     * and result, or an empty builder and a stay when none handles it.
     */
    private Handled transition(EvaluationContext<C> ctx, ReadInput input) {
        var candidates = new ArrayList<>(transitionsFor(byState.get(input.state()).on(), input));
        candidates.addAll(transitionsFor(anyState, input));
        for (var candidate : candidates) {
            var builder = transitionBuilder();
            var ran = run(ctx, builder, input, candidate);
            if (!(ran.next() instanceof Next.Pass)) {
                return new Handled(builder, ran);
            }
        }
        return new Handled(transitionBuilder(), new Ran(Next.stay(), input.state(), null));
    }

    /** Runs one transition, with the transaction as the builder has updated it. */
    private Ran run(EvaluationContext<C> ctx, BulkUpsertBuilder builder, ReadInput input, Keyed<C> transition) {
        var updated = updatedTransactionOf(input.transaction(), builder);
        var next = transition.run().run(new TransitionContext<>(ctx.config(), ctx.subledger(), builder, this),
                new TransitionInput(input.transaction(), input.state(), input.event(), input.signal(), updated));
        if (next == null) {
            throw new StateMachineException("State " + input.state() + " " + transition.path() + ": returned nothing");
        }
        if (next instanceof Go go && !go.state().equals(input.state()) && !transition.to().contains(go.state())) {
            throw new StateMachineException("State " + input.state() + " " + transition.path() + ": went to "
                    + go.state() + ", which is not in its to: " + String.join(", ", transition.to()));
        }
        return new Ran(next, input.state(), transition.path());
    }

    /**
     * When the event is the completed outcome of one of the steps chosen in the current state,
     * proceeds to the step after it. Returns null for any other event.
     */
    private Ran advance(EvaluationContext<C> ctx, BulkUpsertBuilder builder, ReadInput input) {
        var event = input.event();
        if (event.getEventType() != Event.EventTypeEnum.STEP_OUTCOME) {
            return null;
        }
        var step = stepOf(input.transaction(), event).orElse(null);
        var planned = plannedStepsOf(input.transaction());
        var at = step == null ? -1 : planned.indexOf(step.getName());
        if (step == null || step.getStatus() != Step.StatusEnum.COMPLETED
                || !input.state().equals(stateLabelOf(step)) || at < 0) {
            return null;
        }
        return proceed(ctx, builder, input, planned, at + 1);
    }

    /**
     * Adds the step at {@code index} of the steps chosen in the current state, or after the
     * last, runs the state's {@code then}. A state with no {@code then} waits.
     */
    private Ran proceed(EvaluationContext<C> ctx, BulkUpsertBuilder builder, ReadInput input, List<String> planned,
            int index) {
        if (index < planned.size()) {
            writeStep(ctx, builder, input, planned.get(index));
            return new Ran(Next.stay(), input.state(), null);
        }
        var then = byState.get(input.state()).then();
        return then == null ? new Ran(Next.stay(), input.state(), null) : run(ctx, builder, input, then);
    }

    /**
     * Enters the state a move goes to, recording a state transition for the move. Then, by the
     * state: a final state concludes the transaction; any other proceeds from its first chosen
     * step, adding that step or, when its {@code when}s choose none, running its {@code then}.
     * Returns the state the transaction ends in.
     */
    private String enter(EvaluationContext<C> ctx, BulkUpsertBuilder builder, ReadInput input, Ran move) {
        var transaction = input.transaction();
        var previousStates = new ArrayList<>(previousStatesOf(transaction));
        for (var passed = 0; ; passed++) {
            if (passed > byState.size()) {
                throw new StateMachineException(transaction.getUrn()
                        + " passed through more states than the machine has");
            }
            var go = (Go) move.next();
            var state = go.state();
            if (move.from() != null) {
                previousStates.add(move.from());
            }
            var outcome = finalOutcome.get(state);
            if (outcome != null) {
                recordMove(builder, input, move, List.of());
                conclude(builder, input, outcome, go.outcome());
                return state;
            }
            if (go.outcome() != null) {
                throw new StateMachineException("The move to " + state + " gives an outcome, and " + state
                        + " is not a final state");
            }
            var planned = chooseSteps(byState.get(state), new WhenInput(transaction, move.from(),
                    updatedTransactionOf(transaction, builder), List.copyOf(previousStates)));
            recordMove(builder, input, move, planned);
            var here = new ReadInput(transaction, state, input.event(), input.signal());
            var next = proceed(ctx, builder, here, planned, 0);
            if (!next.movesFrom(state)) {
                return state;
            }
            move = next;
        }
    }

    /** Chooses the steps a state runs, in order: those without a {@code when}, and those whose {@code when} agrees. */
    private List<String> chooseSteps(SimpleState<C> state, WhenInput input) {
        return state.steps().stream()
                .filter(step -> step.when() == null || step.when().test(input))
                .map(StepDef::name)
                .toList();
    }

    /**
     * Records one move of the transaction's state, named after the event and the state it goes
     * to, and caused by the event. Its info holds the path of the transition that made the move,
     * the steps chosen on entry and the states expected to follow.
     */
    private void recordMove(BulkUpsertBuilder builder, ReadInput input, Ran move, List<String> plannedSteps) {
        var transaction = input.transaction();
        var event = input.event();
        var state = ((Go) move.next()).state();
        List<String> expected = expectedStates == null ? null : expectedStates.expectedStates(
                new ExpectedStatesInput<>(this, state, transaction, updatedTransactionOf(transaction, builder)));
        if (expected == null) {
            expected = findExpectedStates(state);
        }
        builder.add(Section.LIFECYCLE_STATE_TRANSITIONS, transaction.getTransactionTypeUrn(),
                new StateTransitionInput()
                        .name(event.getName() + "." + state)
                        .transactionUrn(transaction.getUrn())
                        .from(move.from())
                        .to(state)
                        .causationUrn(event.getUrn())
                        .info(new StateTransitionInfo(move.path(), plannedSteps, expected).toMap()));
    }

    /** Concludes the transaction with the final state's status and the move's outcome, caused by the event unless the outcome names its cause. */
    private void conclude(BulkUpsertBuilder builder, ReadInput input, Outcome status, TransactionOutcomeInput given) {
        var transaction = input.transaction();
        var outcome = new TransactionOutcomeInput()
                .transactionUrn(transaction.getUrn())
                .status(status.status())
                .causationUrn(input.event().getUrn());
        if (given != null) {
            if (given.getCausationUrn() != null) {
                outcome.causationUrn(given.getCausationUrn());
            }
            outcome.error(given.getError()).info(given.getInfo()).labels(given.getLabels());
        }
        builder.add(Section.LIFECYCLE_TRANSACTION_OUTCOMES, transaction.getTransactionTypeUrn(), outcome);
    }

    /**
     * Writes the step named {@code name} to the transaction, labelled with the state. The step's
     * own {@code prepare}, then {@code prepareStep}, give its labels and info. Throws when
     * another state already added it.
     */
    private void writeStep(EvaluationContext<C> ctx, BulkUpsertBuilder builder, ReadInput input, String name) {
        var state = input.state();
        var transaction = input.transaction();
        var declaredStep = byState.get(state).steps().stream().filter(s -> s.name().equals(name)).findFirst()
                .orElseThrow(() -> new StateMachineException("Step " + name + " is not one of the steps of state "
                        + state));
        var added = stepsOf(transaction).stream().filter(s -> name.equals(s.getName())).findFirst().orElse(null);
        if (added != null && !state.equals(stateLabelOf(added))) {
            throw new StateMachineException("Step " + name + " was added in state " + stateLabelOf(added)
                    + "; it cannot be added again in " + state);
        }
        StepData own = null;
        if (declaredStep.prepare() != null) {
            own = declaredStep.prepare().prepare(ctx, new PrepareInput(transaction, state, input.event(),
                    updatedTransactionOf(transaction, builder)));
        }
        var step = own == null ? new NewStep(name, null, null) : new NewStep(name, own.labels(), own.info());
        var prepared = step;
        if (prepareStep != null) {
            prepared = prepareStep.prepareStep(step,
                    new PrepareStepInput(transaction, state, updatedTransactionOf(transaction, builder)));
            if (prepared == null) {
                prepared = step;
            }
        }
        if (!name.equals(prepared.name())) {
            throw new StateMachineException("prepareStep renamed step " + name + " to " + prepared.name());
        }
        var labels = new LinkedHashMap<String, String>();
        if (prepared.labels() != null) {
            labels.putAll(prepared.labels());
        }
        labels.put(STEP_STATE_LABEL, state);
        // A step keeps the labels it was first written with when its event is delivered again.
        builder.configure(Section.LIFECYCLE_STEPS, KEEP_STEP_LABELS);
        builder.add(Section.LIFECYCLE_STEPS, transaction.getTransactionTypeUrn(), new StepInput()
                .name(name)
                .transactionUrn(transaction.getUrn())
                .labels(labels)
                .info(prepared.info()));
    }

    // ── Helpers for transitions ──

    /** The URN of the transaction's step named {@code step}. */
    public static String stepUrn(Transaction transaction, String step) {
        return transaction.getUrn() + ":step=" + step;
    }

    /**
     * Concludes one of the transaction's steps from a transition, caused by the event unless the
     * outcome names its cause.
     *
     * @param outcome the step's status, and any error, info and labels; its {@code stepUrn} is set here
     */
    public static void concludeStep(TransitionContext<?> ctx, Transaction transaction, Event event, String step,
            StepOutcomeInput outcome) {
        ctx.builder().add(Section.LIFECYCLE_STEP_OUTCOMES, transaction.getTransactionTypeUrn(), new StepOutcomeInput()
                .stepUrn(stepUrn(transaction, step))
                .status(outcome.getStatus())
                .causationUrn(outcome.getCausationUrn() != null ? outcome.getCausationUrn() : event.getUrn())
                .error(outcome.getError())
                .info(outcome.getInfo())
                .labels(outcome.getLabels()));
    }

    /**
     * The condition a {@code condition-signaled} event reports a signal for.
     *
     * @throws StateMachineException when the event names no condition of the transaction
     */
    public static Condition conditionOf(Transaction transaction, Event event) {
        var conditions = transaction.getConditions() == null ? List.<Condition>of() : transaction.getConditions();
        return conditions.stream().filter(c -> Objects.equals(c.getUrn(), event.getSubjectUrn())).findFirst()
                .orElseThrow(() -> new StateMachineException(event.getUrn() + " names no condition of "
                        + transaction.getUrn()));
    }

    /** The step a {@code step-outcome} event is about: the one whose URN is the event's subject. */
    public static Optional<Step> stepOf(Transaction transaction, Event event) {
        return stepsOf(transaction).stream().filter(s -> Objects.equals(s.getUrn(), event.getSubjectUrn()))
                .findFirst();
    }

    private static List<Step> stepsOf(Transaction transaction) {
        return transaction.getSteps() == null ? List.of() : transaction.getSteps();
    }

    private static String stateLabelOf(Step step) {
        return step.getLabels() == null ? null : step.getLabels().get(STEP_STATE_LABEL);
    }

    // ── Matching ──

    /**
     * The step or condition an event names: the step of {@code step-outcome.<step>}, or the
     * condition of {@code condition-signaled.<condition>.<signal id>}.
     */
    private static String subjectNameOf(Event event) {
        var prefix = event.getEventType().getValue().length() + 1;
        var name = event.getName() == null ? "" : event.getName();
        var rest = name.length() > prefix ? name.substring(prefix) : "";
        if (event.getEventType() != Event.EventTypeEnum.CONDITION_SIGNALED) {
            return rest;
        }
        var signalId = rest.lastIndexOf('.');
        return signalId < 0 ? "" : rest.substring(0, signalId);
    }

    /**
     * Picks the transitions that the event matches, in the order they are tried: for a signal,
     * the transition for its condition; for a step's outcome, {@code stepFailed} for the step,
     * {@code stepOutcome} for the step, {@code stepFailed} for any step, then {@code stepOutcome}
     * for any step. {@code stepFailed} matches only the failed outcome of a step added in the
     * current state.
     */
    private List<Keyed<C>> transitionsFor(Transitions<C> transitions, ReadInput input) {
        var event = input.event();
        var matches = new ArrayList<Keyed<C>>();
        if (event.getEventType() == Event.EventTypeEnum.CONDITION_SIGNALED) {
            var transition = transitions.conditionSignaled().get(subjectNameOf(event));
            if (transition != null) {
                matches.add(transition);
            }
        } else if (event.getEventType() == Event.EventTypeEnum.STEP_OUTCOME) {
            var step = stepOf(input.transaction(), event).orElse(null);
            var failed = step != null && step.getStatus() == Step.StatusEnum.FAILED
                    && input.state().equals(stateLabelOf(step));
            for (var key : List.of(subjectNameOf(event), ANY_STEP)) {
                if (failed && transitions.stepFailed().containsKey(key)) {
                    matches.add(transitions.stepFailed().get(key));
                }
                if (transitions.stepOutcome().containsKey(key)) {
                    matches.add(transitions.stepOutcome().get(key));
                }
            }
        }
        return matches;
    }

    // ── Internals ──

    /** The steps chosen on entering the transaction's current state, from its last state transition. */
    private static List<String> plannedStepsOf(Transaction transaction) {
        var transitions = transaction.getStateTransitions();
        return transitions == null || transitions.isEmpty() ? List.of()
                : StateTransitionInfo.parse(transitions.get(transitions.size() - 1).getInfo()).plannedSteps();
    }

    /** The previous states of a transaction, in the order its transitions record them. */
    private static List<String> previousStatesOf(Transaction transaction) {
        var transitions = transaction.getStateTransitions();
        return transitions == null ? List.of() : transitions.stream()
                .map(io.kaleido.sdk.subledger.model.StateTransition::getFrom)
                .filter(from -> from != null && !from.isEmpty())
                .toList();
    }

    /**
     * The transaction's labels and leg names as read, with the labels and legs the builder holds
     * for it applied as the upsert applies them.
     */
    private static TransactionView updatedTransactionOf(Transaction transaction, BulkUpsertBuilder builder) {
        var lifecycle = builder.toBulkUpsert().json().path("lifecycle");
        var type = transaction.getTransactionTypeUrn();
        var labels = new LinkedHashMap<String, String>();
        if (transaction.getLabels() != null) {
            labels.putAll(transaction.getLabels());
        }
        for (var entry : lifecycle.path("transactions")) {
            if (!entry.path("transactionTypeUrn").asText().equals(type)) {
                continue;
            }
            var keepStored = LabelStrategy.CREATE_OR_IGNORE.value().equals(entry.path("labelStrategy").asText());
            for (var item : entry.path("items")) {
                if (!item.path("name").asText().equals(transaction.getName())) {
                    continue;
                }
                item.path("labels").fields().forEachRemaining(label -> {
                    if (!keepStored || !labels.containsKey(label.getKey())) {
                        labels.put(label.getKey(), label.getValue().asText());
                    }
                });
            }
        }
        var legs = new ArrayList<String>();
        if (transaction.getLegs() != null) {
            transaction.getLegs().forEach(leg -> legs.add(leg.getName()));
        }
        for (var entry : lifecycle.path("legs")) {
            if (!entry.path("transactionTypeUrn").asText().equals(type)) {
                continue;
            }
            for (var item : entry.path("items")) {
                var name = item.path("name").asText();
                if (item.path("transactionUrn").asText().equals(transaction.getUrn()) && !legs.contains(name)) {
                    legs.add(name);
                }
            }
        }
        return new TransactionView(Map.copyOf(labels), List.copyOf(legs));
    }

    /** A builder for one transition, which cannot send: the caller of {@code evaluate} writes the body. */
    private static BulkUpsertBuilder transitionBuilder() {
        return BulkUpsertBuilder.detached(TRANSITION_DEFAULTS);
    }

    // ── Diagram ──

    /**
     * A mermaid {@code stateDiagram-v2} of the machine: one arrow per source and target, labeled
     * with the transitions that take it or "then", and under each state its steps. The machine's
     * own transitions on signals leave one "any state" node, and its transitions on failed steps
     * one "step failed" node.
     */
    public String mermaid() {
        var pathsByArrow = new LinkedHashMap<String, List<String>>();
        var reached = new LinkedHashSet<String>();
        byState.forEach((state, def) -> draw(pathsByArrow, reached, state, def.thenAndOn()));
        draw(pathsByArrow, reached, "anyState", anyState.conditionSignaled().values());
        draw(pathsByArrow, reached, "stepFailed", anyState.stepFailed().values());

        var lines = new ArrayList<String>();
        lines.add("stateDiagram-v2");
        if (!anyState.conditionSignaled().isEmpty()) {
            lines.add("    state \"any state\" as anyState");
        }
        if (!anyState.stepFailed().isEmpty()) {
            lines.add("    state \"step failed\" as stepFailed");
        }
        initialTo.forEach(target -> lines.add("    [*] --> " + target));
        pathsByArrow.forEach((arrow, paths) -> lines.add("    " + arrow + ": " + String.join("<br/>", paths)));
        reached.stream().filter(finalOutcome::containsKey).forEach(state -> lines.add("    " + state + " --> [*]"));
        byState.forEach((state, def) -> {
            if (!def.steps().isEmpty()) {
                lines.add("    " + state + ": " + String.join("<br/>", def.stepNames()));
            }
        });
        return String.join("\n", lines);
    }

    private void draw(Map<String, List<String>> pathsByArrow, Set<String> reached, String from,
            Iterable<Keyed<C>> transitions) {
        for (var transition : transitions) {
            for (var target : transition.to()) {
                pathsByArrow.computeIfAbsent(from + " --> " + target, arrow -> new ArrayList<>())
                        .add(transition.path());
                reached.add(target);
            }
        }
    }

    // ── Definition builders ──

    /**
     * What a state and the machine both declare: transitions on signals and on failed steps.
     *
     * @param <C> the type of the handler's config
     * @param <B> the builder itself
     */
    public abstract static sealed class TransitionsBuilder<C, B> permits Builder, StateBuilder {
        final String owner;
        final Map<String, Keyed<C>> conditionSignaled = new LinkedHashMap<>();
        final Map<String, Keyed<C>> stepFailed = new LinkedHashMap<>();
        final Map<String, Keyed<C>> stepOutcome = new LinkedHashMap<>();

        private TransitionsBuilder(String owner) {
            this.owner = owner;
        }

        abstract B self();

        /**
         * On a signal that meets one of the transaction's conditions.
         *
         * @param condition the condition's whole name
         */
        public B onConditionSignaled(String condition, Transition<C> transition) {
            return put(conditionSignaled, CONDITION_SIGNALED, condition, transition);
        }

        /** As {@link #onConditionSignaled(String, Transition)}, always with the same result. */
        public B onConditionSignaled(String condition, Next result) {
            return onConditionSignaled(condition, Transition.of(result));
        }

        /**
         * On the failed outcome of a step added in the current state.
         *
         * @param step the step's name, or {@link StateMachine#ANY_STEP}
         */
        public B onStepFailed(String step, Transition<C> transition) {
            return put(stepFailed, STEP_FAILED, step, transition);
        }

        /** As {@link #onStepFailed(String, Transition)}, always with the same result. */
        public B onStepFailed(String step, Next result) {
            return onStepFailed(step, Transition.of(result));
        }

        B put(Map<String, Keyed<C>> transitions, String type, String name, Transition<C> transition) {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(transition, "transition");
            if (transitions.put(name, Keyed.of(type + "." + name, transition)) != null) {
                throw new IllegalArgumentException(owner + " " + type + "." + name + " is declared twice");
            }
            return self();
        }

        Transitions<C> transitions() {
            return new Transitions<>(new LinkedHashMap<>(conditionSignaled), new LinkedHashMap<>(stepFailed),
                    new LinkedHashMap<>(stepOutcome));
        }
    }

    /**
     * Declares a machine: its initial transition, its states in display order, the transitions
     * that apply in every non-final state, and its options. {@link #build()} refuses a
     * definition that is not valid.
     */
    public static final class Builder<C> extends TransitionsBuilder<C, Builder<C>> {
        private List<String> initialTo = List.of();
        private InitialFn<C> initialRun;
        /** A {@link StateBuilder} for a simple state, an {@link Outcome} for a final one. */
        private final Map<String, Object> states = new LinkedHashMap<>();
        private Predicate<Transaction> transactionFilter;
        private ExpectedStatesFn<C> expectedStates;
        private PrepareStepFn prepareStep;

        private Builder() {
            super("The machine's");
        }

        @Override
        Builder<C> self() {
            return this;
        }

        /** The state a transaction enters on its first evaluation, on its {@code transaction-created} event. */
        public Builder<C> initial(Go go) {
            Objects.requireNonNull(go, "go");
            return initial(List.of(go.state()), (ctx, input) -> go);
        }

        /**
         * The transition a transaction takes on its first evaluation.
         *
         * @param to  the states the transaction may enter first
         * @param run decides the transition: a move to one of {@code to}
         */
        public Builder<C> initial(List<String> to, InitialFn<C> run) {
            this.initialTo = List.copyOf(to);
            this.initialRun = Objects.requireNonNull(run, "run");
            return this;
        }

        /** Declares a state that has no steps and no transitions of its own. */
        public Builder<C> state(String name) {
            return state(name, state -> {
            });
        }

        /**
         * Declares a state a transaction passes through. A state with steps runs them in order,
         * then moves on through its {@code then}; a state without steps only waits for an event.
         */
        public Builder<C> state(String name, Consumer<StateBuilder<C>> configure) {
            var state = new StateBuilder<C>(name);
            configure.accept(state);
            return declare(name, state);
        }

        /** Declares a state that concludes the transaction with {@code outcome} on entry. It has no steps or transitions. */
        public Builder<C> finalState(String name, Outcome outcome) {
            return declare(name, Objects.requireNonNull(outcome, "outcome"));
        }

        /** Declares the machine's states together, in their display order. */
        public Builder<C> states(Consumer<States<C>> declare) {
            declare.accept(new States<>(this));
            return this;
        }

        /** Declares together the transitions that apply in every state that is not final. */
        public Builder<C> on(Consumer<On<C>> declare) {
            declare.accept(new On<>(this));
            return this;
        }

        private Builder<C> declare(String name, Object state) {
            Objects.requireNonNull(name, "name");
            if (states.put(name, state) != null) {
                throw new IllegalArgumentException("State " + name + " is declared twice");
            }
            return this;
        }

        /** Whether the machine drives a transaction, for hosts that run several machines. Defaults to every transaction. */
        public Builder<C> transactionFilter(Predicate<Transaction> transactionFilter) {
            this.transactionFilter = transactionFilter;
            return this;
        }

        /**
         * Predicts the states a transaction is expected to pass through after entering a state.
         * Defaults to {@link StateMachine#findExpectedStates}. This is not a promise, only a
         * prediction, for instance to show the states to come.
         */
        public Builder<C> expectedStates(ExpectedStatesFn<C> expectedStates) {
            this.expectedStates = expectedStates;
            return this;
        }

        /**
         * Adds labels or info to every step before the machine writes it. Runs after the step's
         * own {@code prepare}. It cannot rename the step.
         */
        public Builder<C> prepareStep(PrepareStepFn prepareStep) {
            this.prepareStep = prepareStep;
            return this;
        }

        /**
         * The machine.
         *
         * @throws IllegalArgumentException when the definition is not valid
         */
        public StateMachine<C> build() {
            return new StateMachine<>(this);
        }
    }

    /** Declares one state: its steps, its {@code then}, and its transitions. */
    public static final class StateBuilder<C> extends TransitionsBuilder<C, StateBuilder<C>> {
        private final List<StepDef<C>> steps = new ArrayList<>();
        private Keyed<C> then;

        private StateBuilder(String name) {
            super("State " + name);
        }

        @Override
        StateBuilder<C> self() {
            return this;
        }

        /** Steps the state runs, in order, after those already declared. */
        public StateBuilder<C> steps(String... names) {
            for (var name : names) {
                step(name);
            }
            return this;
        }

        /** A step the state always runs. */
        public StateBuilder<C> step(String name) {
            return step(name, null, null);
        }

        /** A step the state runs when {@code when} agrees, asked once on entering the state. */
        public StateBuilder<C> step(String name, WhenFn when) {
            return step(name, when, null);
        }

        /** A step whose labels and info {@code prepare} gives when the machine adds it. */
        public StateBuilder<C> step(String name, PrepareFn<C> prepare) {
            return step(name, null, prepare);
        }

        /** A step with both a {@code when} and a {@code prepare}; either may be null. */
        public StateBuilder<C> step(String name, WhenFn when, PrepareFn<C> prepare) {
            steps.add(new StepDef<>(name, when, prepare));
            return this;
        }

        /** Runs after the last chosen step completes, or on entry when no step is chosen. */
        public StateBuilder<C> then(Transition<C> transition) {
            this.then = Keyed.of(THEN, Objects.requireNonNull(transition, "transition"));
            return this;
        }

        /** As {@link #then(Transition)}, always with the same result. */
        public StateBuilder<C> then(Next result) {
            return then(Transition.of(result));
        }

        /**
         * On a step's outcome, completed or failed, whichever state added the step.
         *
         * @param step the step's name, or {@link StateMachine#ANY_STEP}
         */
        public StateBuilder<C> onStepOutcome(String step, Transition<C> transition) {
            return put(stepOutcome, STEP_OUTCOME, step, transition);
        }

        /** As {@link #onStepOutcome(String, Transition)}, always with the same result. */
        public StateBuilder<C> onStepOutcome(String step, Next result) {
            return onStepOutcome(step, Transition.of(result));
        }

        /** Declares the state's transitions together. */
        public StateBuilder<C> on(Consumer<StateOn<C>> declare) {
            declare.accept(new StateOn<>(this));
            return this;
        }

        private SimpleState<C> build() {
            return new SimpleState<>(List.copyOf(steps), then, transitions());
        }
    }

    /** The states of a machine, as {@link Builder#states} declares them. */
    public static final class States<C> {
        private final Builder<C> machine;

        private States(Builder<C> machine) {
            this.machine = machine;
        }

        /** As {@link Builder#state(String)}. */
        public States<C> state(String name) {
            machine.state(name);
            return this;
        }

        /** As {@link Builder#state(String, Consumer)}. */
        public States<C> state(String name, Consumer<StateBuilder<C>> configure) {
            machine.state(name, configure);
            return this;
        }

        /** As {@link Builder#finalState(String, Outcome)}. */
        public States<C> finalState(String name, Outcome outcome) {
            machine.finalState(name, outcome);
            return this;
        }
    }

    /** The transitions of a machine, as {@link Builder#on} declares them. */
    public static final class On<C> {
        private final Builder<C> machine;

        private On(Builder<C> machine) {
            this.machine = machine;
        }

        /** As {@link TransitionsBuilder#onConditionSignaled(String, Transition)}. */
        public On<C> conditionSignaled(String condition, Transition<C> transition) {
            machine.onConditionSignaled(condition, transition);
            return this;
        }

        /** As {@link TransitionsBuilder#onConditionSignaled(String, Next)}. */
        public On<C> conditionSignaled(String condition, Next result) {
            machine.onConditionSignaled(condition, result);
            return this;
        }

        /** As {@link TransitionsBuilder#onStepFailed(String, Transition)}. */
        public On<C> stepFailed(String step, Transition<C> transition) {
            machine.onStepFailed(step, transition);
            return this;
        }

        /** As {@link TransitionsBuilder#onStepFailed(String, Next)}. */
        public On<C> stepFailed(String step, Next result) {
            machine.onStepFailed(step, result);
            return this;
        }
    }

    /** The transitions of a state, as {@link StateBuilder#on} declares them. */
    public static final class StateOn<C> {
        private final StateBuilder<C> state;

        private StateOn(StateBuilder<C> state) {
            this.state = state;
        }

        /** As {@link TransitionsBuilder#onConditionSignaled(String, Transition)}. */
        public StateOn<C> conditionSignaled(String condition, Transition<C> transition) {
            state.onConditionSignaled(condition, transition);
            return this;
        }

        /** As {@link TransitionsBuilder#onConditionSignaled(String, Next)}. */
        public StateOn<C> conditionSignaled(String condition, Next result) {
            state.onConditionSignaled(condition, result);
            return this;
        }

        /** As {@link TransitionsBuilder#onStepFailed(String, Transition)}. */
        public StateOn<C> stepFailed(String step, Transition<C> transition) {
            state.onStepFailed(step, transition);
            return this;
        }

        /** As {@link TransitionsBuilder#onStepFailed(String, Next)}. */
        public StateOn<C> stepFailed(String step, Next result) {
            state.onStepFailed(step, result);
            return this;
        }

        /** As {@link StateBuilder#onStepOutcome(String, Transition)}. */
        public StateOn<C> stepOutcome(String step, Transition<C> transition) {
            state.onStepOutcome(step, transition);
            return this;
        }

        /** As {@link StateBuilder#onStepOutcome(String, Next)}. */
        public StateOn<C> stepOutcome(String step, Next result) {
            state.onStepOutcome(step, result);
            return this;
        }
    }
}
