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

import io.kaleido.sdk.subledger.model.Transaction;
import io.kaleido.sdk.subledger.statemachine.Next.Go;
import io.kaleido.sdk.subledger.statemachine.StateMachine.Builder;
import io.kaleido.sdk.subledger.statemachine.StateMachine.ExpectedStatesFn;
import io.kaleido.sdk.subledger.statemachine.StateMachine.PrepareStepFn;
import io.kaleido.sdk.subledger.statemachine.StateMachine.StateBuilder;
import io.kaleido.sdk.subledger.statemachine.StateMachine.TransitionsBuilder;
import io.kaleido.sdk.subledger.statemachine.StepDef.PrepareFn;
import io.kaleido.sdk.subledger.statemachine.StepDef.WhenFn;
import io.kaleido.sdk.subledger.statemachine.Transition.InitialFn;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Declares a machine as one nested expression, in the shape of the definition itself: the
 * machine holds its states, and each state its steps and transitions. It is another way to
 * write what {@link StateMachine#define()} builds, and gives the same machine, refused for the
 * same reasons.
 *
 * <pre>{@code
 * import static io.kaleido.sdk.subledger.statemachine.Definition.*;
 * import static io.kaleido.sdk.subledger.statemachine.Next.go;
 * import static io.kaleido.sdk.subledger.statemachine.Outcome.*;
 *
 * StateMachine<Void> payment = stateMachine(
 *         initial(go("accepted")),
 *         states(
 *                 state("accepted",
 *                         steps("reserve", "settle"),
 *                         then(go("settled"))),
 *                 finalState("settled", COMPLETED),
 *                 finalState("failed", FAILED)),
 *         on(
 *                 stepFailed(StateMachine.ANY_STEP, go("failed"))));
 * }</pre>
 *
 * <p>The type of the handler's config comes from the variable the machine is assigned to. Where
 * there is none, give it: {@code Definition.<Config>stateMachine(...)}.
 */
public final class Definition {

    private Definition() {
    }

    /** A part of a machine: its initial transition, its states, its transitions or an option. */
    public sealed interface MachinePart<C> permits On, OfMachine {
    }

    /** A state of a machine, as {@link #state} or {@link #finalState} gives. */
    public sealed interface StateDef<C> permits OfStates {
    }

    /** A part of a state: its steps, its {@code then} or its transitions. */
    public sealed interface StatePart<C> permits On, OfState {
    }

    /** The transitions of a machine or of a state, as {@link #on} gives. */
    public sealed interface On<C> extends MachinePart<C>, StatePart<C> permits Transitions {
    }

    /** A transition on a type of event, as {@link #conditionSignaled}, {@link #stepFailed} or {@link #stepOutcome} gives. */
    public sealed interface OnPart<C> permits OfTransitions {
    }

    private record OfMachine<C>(Consumer<Builder<C>> apply) implements MachinePart<C> {
    }

    private record OfStates<C>(Consumer<Builder<C>> apply) implements StateDef<C> {
    }

    private record OfState<C>(Consumer<StateBuilder<C>> apply) implements StatePart<C> {
    }

    private record OfTransitions<C>(Consumer<TransitionsBuilder<C, ?>> apply) implements OnPart<C> {
    }

    private record Transitions<C>(List<OnPart<C>> parts) implements On<C> {
        void apply(TransitionsBuilder<C, ?> builder) {
            for (OnPart<C> part : parts) {
                ((OfTransitions<C>) part).apply().accept(builder);
            }
        }
    }

    /**
     * A machine of these parts.
     *
     * @throws IllegalArgumentException when the definition is not valid
     */
    @SafeVarargs
    public static <C> StateMachine<C> stateMachine(MachinePart<C>... parts) {
        Builder<C> builder = StateMachine.define();
        for (MachinePart<C> part : parts) {
            Objects.requireNonNull(part, "part");
            if (part instanceof OfMachine<C> of) {
                of.apply().accept(builder);
            } else {
                ((Transitions<C>) part).apply(builder);
            }
        }
        return builder.build();
    }

    // ----- the machine's parts -----

    /** The initial transition: always to the same state. */
    public static <C> MachinePart<C> initial(Go go) {
        return new OfMachine<>(builder -> builder.initial(go));
    }

    /**
     * The initial transition, decided when it runs.
     *
     * @param to the states it may move the transaction to
     */
    public static <C> MachinePart<C> initial(List<String> to, InitialFn<C> run) {
        return new OfMachine<>(builder -> builder.initial(to, run));
    }

    /** The machine's states, in their display order. */
    @SafeVarargs
    public static <C> MachinePart<C> states(StateDef<C>... states) {
        List<StateDef<C>> all = List.of(states);
        return new OfMachine<>(builder -> all.forEach(state -> ((OfStates<C>) state).apply().accept(builder)));
    }

    /**
     * The transitions of the machine, which apply in every state that is not final, or those of
     * a state.
     */
    @SafeVarargs
    public static <C> On<C> on(OnPart<C>... transitions) {
        return new Transitions<>(List.of(transitions));
    }

    /** Which transactions the machine drives, where several machines share a stream of events. */
    public static <C> MachinePart<C> transactionFilter(Predicate<Transaction> filter) {
        return new OfMachine<>(builder -> builder.transactionFilter(filter));
    }

    /** Replaces the rule for the expected states a move records. */
    public static <C> MachinePart<C> expectedStates(ExpectedStatesFn<C> expectedStates) {
        return new OfMachine<>(builder -> builder.expectedStates(expectedStates));
    }

    /** Adds labels or info to every step the machine adds. */
    public static <C> MachinePart<C> prepareStep(PrepareStepFn prepareStep) {
        return new OfMachine<>(builder -> builder.prepareStep(prepareStep));
    }

    // ----- states -----

    /** A state a transaction passes through, of these parts; with none, a state that waits for an event. */
    @SafeVarargs
    public static <C> StateDef<C> state(String name, StatePart<C>... parts) {
        List<StatePart<C>> all = List.of(parts);
        return new OfStates<>(builder -> builder.state(name, state -> {
            for (StatePart<C> part : all) {
                if (part instanceof OfState<C> of) {
                    of.apply().accept(state);
                } else {
                    ((Transitions<C>) part).apply(state);
                }
            }
        }));
    }

    /** A state that concludes the transaction with {@code outcome} on entry. */
    public static <C> StateDef<C> finalState(String name, Outcome outcome) {
        return new OfStates<>(builder -> builder.finalState(name, outcome));
    }

    // ----- a state's parts -----

    /** Steps that always run, in this order. */
    public static <C> StatePart<C> steps(String... names) {
        String[] all = names.clone();
        return new OfState<>(state -> state.steps(all));
    }

    /** A step that always runs. */
    public static <C> StatePart<C> step(String name) {
        return new OfState<>(state -> state.step(name));
    }

    /** A step that runs only when {@code when} agrees, asked on entering the state. */
    public static <C> StatePart<C> step(String name, WhenFn when) {
        return new OfState<>(state -> state.step(name, when));
    }

    /** A step given its labels and info when the machine adds it. */
    public static <C> StatePart<C> step(String name, PrepareFn<C> prepare) {
        return new OfState<>(state -> state.step(name, prepare));
    }

    /** A step that runs only when {@code when} agrees, given its labels and info when the machine adds it. */
    public static <C> StatePart<C> step(String name, WhenFn when, PrepareFn<C> prepare) {
        return new OfState<>(state -> state.step(name, when, prepare));
    }

    /** What happens after the state's last step. */
    public static <C> StatePart<C> then(Transition<C> transition) {
        return new OfState<>(state -> state.then(transition));
    }

    /** As {@link #then(Transition)}, always with the same result. */
    public static <C> StatePart<C> then(Next result) {
        return new OfState<>(state -> state.then(result));
    }

    // ----- transitions -----

    /**
     * On a signal that meets one of the transaction's conditions.
     *
     * @param condition the condition's whole name
     */
    public static <C> OnPart<C> conditionSignaled(String condition, Transition<C> transition) {
        return new OfTransitions<>(builder -> builder.onConditionSignaled(condition, transition));
    }

    /** As {@link #conditionSignaled(String, Transition)}, always with the same result. */
    public static <C> OnPart<C> conditionSignaled(String condition, Next result) {
        return new OfTransitions<>(builder -> builder.onConditionSignaled(condition, result));
    }

    /**
     * On the failed outcome of a step added in the current state.
     *
     * @param step the step's name, or {@link StateMachine#ANY_STEP}
     */
    public static <C> OnPart<C> stepFailed(String step, Transition<C> transition) {
        return new OfTransitions<>(builder -> builder.onStepFailed(step, transition));
    }

    /** As {@link #stepFailed(String, Transition)}, always with the same result. */
    public static <C> OnPart<C> stepFailed(String step, Next result) {
        return new OfTransitions<>(builder -> builder.onStepFailed(step, result));
    }

    /**
     * On a step's outcome, completed or failed, whichever state added the step. Only a state has
     * these: among the machine's transitions it is refused.
     *
     * @param step the step's name, or {@link StateMachine#ANY_STEP}
     */
    public static <C> OnPart<C> stepOutcome(String step, Transition<C> transition) {
        Objects.requireNonNull(transition, "transition");
        return new OfTransitions<>(builder -> {
            if (!(builder instanceof StateBuilder<?>)) {
                throw new IllegalArgumentException(
                        "The machine's stepOutcome." + step + ": only a state has stepOutcome transitions");
            }
            // A builder of C's transitions that is a state's builder is a StateBuilder<C>.
            @SuppressWarnings("unchecked")
            StateBuilder<C> state = (StateBuilder<C>) builder;
            state.onStepOutcome(step, transition);
        });
    }

    /** As {@link #stepOutcome(String, Transition)}, always with the same result. */
    public static <C> OnPart<C> stepOutcome(String step, Next result) {
        return stepOutcome(step, Transition.of(result));
    }
}
