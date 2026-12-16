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

import io.kaleido.sdk.subledger.model.Event;
import io.kaleido.sdk.subledger.model.Transaction;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * A step a state declares.
 *
 * @param name    the step's name
 * @param when    whether the transaction runs the step, asked once on entering the state; null
 *                for a step that always runs
 * @param prepare gives the step its labels and info when the machine adds it; null for none
 * @param <C>     the type of the handler's config
 */
public record StepDef<C>(String name, WhenFn when, PrepareFn<C> prepare) {

    public StepDef {
        Objects.requireNonNull(name, "name");
    }

    /** Whether a transaction runs a step, asked once on entering the step's state. */
    @FunctionalInterface
    public interface WhenFn {
        boolean test(WhenInput input);
    }

    /** Gives a step its labels and info, when the machine adds the step. It may read the subledger. */
    @FunctionalInterface
    public interface PrepareFn<C> {
        StepData prepare(EvaluationContext<C> ctx, PrepareInput input);
    }

    /**
     * The input to a step's {@code when}.
     *
     * @param transaction        the transaction as it was before the event's evaluation
     * @param from               the state the transaction moved from; null for the state its
     *                           initial transition enters
     * @param updatedTransaction the transaction as this evaluation has updated it so far
     * @param previousStates     the states the transaction has left, in order, including those
     *                           passed in this evaluation
     */
    public record WhenInput(Transaction transaction, String from, TransactionView updatedTransaction,
                            List<String> previousStates) {
    }

    /**
     * The input to a step's {@code prepare}.
     *
     * @param transaction        the transaction as it was before the event's evaluation
     * @param state              the state the step is added in
     * @param event              the event being evaluated: the one that moved the transaction into
     *                           the state, or the outcome of the state's previous step
     * @param updatedTransaction the transaction as this evaluation has updated it so far
     */
    public record PrepareInput(Transaction transaction, String state, Event event,
                               TransactionView updatedTransaction) {
    }

    /**
     * The labels and info a step's {@code prepare} gives it.
     *
     * @param labels the step's labels; null for none
     * @param info   the step's info; null for none
     */
    public record StepData(Map<String, String> labels, Map<String, Object> info) {

        public static StepData labels(Map<String, String> labels) {
            return new StepData(labels, null);
        }

        public static StepData info(Map<String, Object> info) {
            return new StepData(null, info);
        }
    }
}
