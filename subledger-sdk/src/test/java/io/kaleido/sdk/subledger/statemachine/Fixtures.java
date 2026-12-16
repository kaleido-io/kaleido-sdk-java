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

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import io.kaleido.sdk.core.JSON;
import io.kaleido.sdk.subledger.model.BulkQueryResult;
import io.kaleido.sdk.subledger.model.Event;
import io.kaleido.sdk.subledger.model.StateTransition;
import io.kaleido.sdk.subledger.model.Step;
import io.kaleido.sdk.subledger.model.Transaction;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** A transaction, its events and its steps, as the subledger would return them. */
final class Fixtures {

    static final String TYPE = "urn:kld:transactiontype=td-transfer";
    static final String TX = TYPE + ":transaction=tx1";
    static final String T0 = "2026-10-13T00:00:00Z";

    /** A context with no config, whose reads find nothing. */
    static final EvaluationContext<Void> CTX =
            new EvaluationContext<>(null, query -> new BulkQueryResult(JSON.MAPPER.createObjectNode()));

    private Fixtures() {
    }

    /** JSON written with single quotes. */
    static JsonNode json(String text) {
        try {
            return JSON.MAPPER.readTree(text.replace('\'', '"'));
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException(e);
        }
    }

    /** An active transaction with no state. */
    static Transaction record() {
        return new Transaction().id(1L).created(T0).updated(T0).urn(TX).name("tx1").transactionTypeUrn(TYPE)
                .status(Transaction.StatusEnum.ACTIVE).steps(new ArrayList<>());
    }

    static Transaction inState(String state, Step... steps) {
        return record().state(state).steps(new ArrayList<>(Arrays.asList(steps)));
    }

    /** A transaction in {@code state}, entered with {@code plannedSteps} after {@code previousStates}, both comma separated. */
    static Transaction planned(String state, String plannedSteps, String previousStates, Step... steps) {
        var states = new ArrayList<>(split(previousStates));
        states.add(state);
        return inState(state, steps).stateTransitions(movedThrough(states, split(plannedSteps)));
    }

    static Transaction planned(String state, String plannedSteps, Step... steps) {
        return planned(state, plannedSteps, "", steps);
    }

    private static List<String> split(String names) {
        return names.isEmpty() ? List.of() : List.of(names.split(","));
    }

    /** The state transitions of a transaction moved through {@code states}, in order, from its first. */
    static List<StateTransition> movedThrough(List<String> states, List<String> plannedSteps) {
        var moves = new ArrayList<StateTransition>();
        for (var i = 0; i < states.size(); i++) {
            var last = i == states.size() - 1;
            moves.add(new StateTransition().id(1L).created(T0).updated(T0)
                    .urn(TX + ":statetransition=m" + i).name("m" + i).transactionTypeUrn(TYPE).transactionUrn(TX)
                    .from(i > 0 ? states.get(i - 1) : null).to(states.get(i))
                    .info(new StateTransitionInfo(i > 0 ? "then" : "initial", last ? plannedSteps : List.of(),
                            List.of()).toMap()));
        }
        return moves;
    }

    static Event event(String name, String subject) {
        return new Event().id(1L).created(T0).updated(T0).urn(TX + ":event=" + name).name(name)
                .eventType(Event.EventTypeEnum.fromValue(name.split("\\.")[0]))
                .transactionTypeUrn(TYPE).transactionUrn(TX).subjectUrn(subject);
    }

    static Event event(String name) {
        return event(name, TX);
    }

    /** A step added in {@code state}. */
    static Step step(String name, String state, Step.StatusEnum status) {
        return new Step().id(1L).created(T0).updated(T0).urn(TX + ":step=" + name).name(name)
                .transactionTypeUrn(TYPE).transactionUrn(TX).status(status).labels(Map.of("state", state));
    }

    /** The event of a step's outcome. */
    static Event outcome(String step) {
        return event("step-outcome." + step, TX + ":step=" + step);
    }

    static Event signaled(String condition) {
        return signaled(condition, "1");
    }

    static Event signaled(String condition, String signalId) {
        return event("condition-signaled." + condition + "." + signalId, TX + ":condition=" + condition);
    }

    // ── What a result writes ──

    private static List<JsonNode> itemsOf(Optional<EvaluationResult> result, String section) {
        var items = new ArrayList<JsonNode>();
        result.ifPresent(r -> r.body().json().at("/lifecycle/" + section)
                .forEach(entry -> entry.path("items").forEach(items::add)));
        return items;
    }

    /** The state transitions written, in order. */
    static List<JsonNode> movesOf(Optional<EvaluationResult> result) {
        return itemsOf(result, "stateTransitions");
    }

    /** The info of the last state transition written. */
    static JsonNode infoOf(Optional<EvaluationResult> result) {
        var moves = movesOf(result);
        return moves.get(moves.size() - 1).get("info");
    }

    /** The names of the steps written. */
    static List<String> stepsOf(Optional<EvaluationResult> result) {
        return itemsOf(result, "steps").stream().map(step -> step.get("name").asText()).toList();
    }

    static List<JsonNode> outcomesOf(Optional<EvaluationResult> result) {
        return itemsOf(result, "transactionOutcomes");
    }

    /** The labels written on the transaction, or a missing node when none are. */
    static JsonNode labelsOf(Optional<EvaluationResult> result) {
        return result.orElseThrow().body().json().at("/lifecycle/transactions/0/items/0/labels");
    }
}
