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
import java.util.Objects;

/**
 * A transition on an event: a function that adds the rows to write and says what happens next,
 * and the states it may move the transaction to.
 *
 * <pre>{@code
 * Transition.of(go("settled"))                                    // always the same result
 * Transition.to(List.of("cancelled", "failed"), (ctx, input) ->   // decided when it runs
 *         paid(input) ? go("cancelled") : go("failed"))
 * Transition.staying((ctx, input) -> seen(input) ? stay() : pass())   // never moves
 * }</pre>
 *
 * @param <C> the type of the handler's config
 */
public final class Transition<C> {

    private final List<String> to;
    private final TransitionFn<C> run;

    private Transition(List<String> to, TransitionFn<C> run) {
        this.to = List.copyOf(to);
        this.run = Objects.requireNonNull(run, "run");
    }

    /** A transition that always gives {@code result}. */
    public static <C> Transition<C> of(Next result) {
        Objects.requireNonNull(result, "result");
        return new Transition<>(result instanceof Next.Go go ? List.of(go.state()) : List.of(), (ctx, input) -> result);
    }

    /**
     * A transition that may move the transaction.
     *
     * @param to  the states it may move the transaction to; a move to any other is refused when
     *            it happens
     * @param run decides the transition: a move to one of {@code to}, a stay or a pass
     */
    public static <C> Transition<C> to(List<String> to, TransitionFn<C> run) {
        return new Transition<>(to, run);
    }

    /** A transition that always stays or passes. */
    public static <C> Transition<C> staying(StayingFn<C> run) {
        Objects.requireNonNull(run, "run");
        return new Transition<>(List.of(), run::run);
    }

    /** The states the transition may move the transaction to; none for one that only stays or passes. */
    public List<String> to() {
        return to;
    }

    /** The function that decides the transition. */
    public TransitionFn<C> run() {
        return run;
    }

    /** Decides a transition: it adds the rows to write to the context's builder, and returns what happens next. */
    @FunctionalInterface
    public interface TransitionFn<C> {
        Next run(TransitionContext<C> ctx, TransitionInput input);
    }

    /** Decides a transition that cannot move the transaction: a stay or a pass. */
    @FunctionalInterface
    public interface StayingFn<C> {
        Next.StayOrPass run(TransitionContext<C> ctx, TransitionInput input);
    }

    /** Decides the initial transition: a move to one of its states. */
    @FunctionalInterface
    public interface InitialFn<C> {
        Next.Go run(TransitionContext<C> ctx, InitialInput input);
    }
}
