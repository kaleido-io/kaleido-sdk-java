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

import com.fasterxml.jackson.databind.JsonNode;
import io.kaleido.sdk.core.JSON;
import io.kaleido.sdk.subledger.BulkQuery;
import io.kaleido.sdk.subledger.BulkUpsert;
import io.kaleido.sdk.subledger.SubledgerReader;
import io.kaleido.sdk.subledger.SubledgerWriter;
import io.kaleido.sdk.subledger.model.BulkQueryResult;
import io.kaleido.sdk.subledger.model.BulkUpsertResult;
import io.kaleido.sdk.subledger.model.Event;
import io.kaleido.sdk.subledger.model.Signal;
import io.kaleido.sdk.subledger.model.Transaction;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static io.kaleido.sdk.subledger.statemachine.Fixtures.*;
import static io.kaleido.sdk.subledger.statemachine.Next.go;
import static io.kaleido.sdk.subledger.statemachine.Next.stay;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StateMachinesTest {

    /** A subledger that answers every query with the same transactions, and records what it is asked and sent. */
    private static final class Client implements SubledgerReader, SubledgerWriter {
        final List<JsonNode> queries = new ArrayList<>();
        final List<JsonNode> upserts = new ArrayList<>();
        private final JsonNode found;
        RuntimeException failWrites;

        Client(Signal signal, Transaction... transactions) {
            var lifecycle = JSON.MAPPER.createObjectNode();
            lifecycle.putArray("transactions").addObject().set("items", JSON.MAPPER.valueToTree(List.of(transactions)));
            if (signal != null) {
                lifecycle.putObject("signals").set("items", JSON.MAPPER.valueToTree(List.of(signal)));
            }
            this.found = JSON.MAPPER.createObjectNode().set("lifecycle", lifecycle);
        }

        @Override
        public BulkQueryResult bulkQuery(BulkQuery query) {
            queries.add(query.json());
            return new BulkQueryResult(found);
        }

        @Override
        public BulkUpsertResult bulkUpsert(BulkUpsert upsert) {
            if (failWrites != null) {
                throw failWrites;
            }
            upserts.add(upsert.json());
            return null;
        }

        /** The state and info of each move the first upsert wrote. */
        List<String> written() {
            var moves = new ArrayList<String>();
            upserts.get(0).at("/lifecycle/stateTransitions/0/items")
                    .forEach(move -> moves.add(move.get("to").asText() + " " + move.get("info")));
            return moves;
        }
    }

    private final StateMachine<Void> machine = StateMachine.<Void>define()
            .initial(go("start"))
            .state("start", s -> s.onConditionSignaled("poke", go("done")))
            .finalState("done", Outcome.COMPLETED)
            .build();

    private void handle(Client client, Event... events) {
        StateMachines.handleEvents(null, client, List.of(machine), List.of(events));
    }

    @Test
    void readsEachEventsTransactionAndWritesEachEventsBody() {
        var client = new Client(null, record());

        handle(client, event("transaction-created"));

        // Compared as text: the limit is a long in the query and an int once parsed.
        assertEquals(1, client.queries.size());
        assertEquals(json("""
                {'lifecycle': {'transactions': [{'transactionTypeUrn': '%s',
                    'equal': [{'field': 'urn', 'value': '%s'}], 'limit': 1}]},
                 'options': {'includeChildren': true}}""".formatted(TYPE, TX)).toString(), client.queries.get(0).toString());
        assertEquals(List.of("start {\"path\":\"initial\",\"plannedSteps\":[],\"expectedStates\":[\"done\"]}"),
                client.written());
    }

    @Test
    void readsTheTransactionAgainForEachEvent() {
        var client = new Client(null, record());

        handle(client, event("transaction-created"), event("transaction-created"));

        assertEquals(2, client.queries.size());
        assertEquals(2, client.upserts.size());
    }

    @Test
    void propagatesAFailedWriteAndLeavesTheEventsAfterIt() {
        var client = new Client(null, record());
        client.failWrites = new IllegalStateException("503 unavailable");

        var thrown = assertThrows(IllegalStateException.class,
                () -> handle(client, event("transaction-created"), event("transaction-created")));

        assertEquals("503 unavailable", thrown.getMessage());
        assertEquals(1, client.queries.size());
    }

    @Test
    void skipsAnEventNoMachineHandlesWithoutARead() {
        var client = new Client(null, record());

        handle(client, event("step-added.x"));

        assertTrue(client.queries.isEmpty());
    }

    private static StateMachine<Void> byRole(String role, String initialState) {
        return StateMachine.<Void>define()
                .initial(go(initialState))
                .state(initialState)
                .transactionFilter(tx -> tx.getLabels() != null && role.equals(tx.getLabels().get("role")))
                .build();
    }

    @Test
    void evaluatesWithTheFirstMachineWhoseTransactionFilterAcceptsTheTransaction() {
        var client = new Client(null, record().labels(Map.of("role", "b")));

        StateMachines.handleEvents(null, client, List.of(byRole("a", "a-start"), byRole("b", "b-start")),
                List.of(event("transaction-created")));

        assertEquals(List.of("b-start {\"path\":\"initial\",\"plannedSteps\":[],\"expectedStates\":[]}"),
                client.written());
    }

    @Test
    void skipsAnEventWhoseTransactionNoMachinesFilterAccepts() {
        var client = new Client(null, record());

        StateMachines.handleEvents(null, client, List.of(byRole("a", "a-start")), List.of(event("transaction-created")));

        assertEquals(1, client.queries.size());
        assertTrue(client.upserts.isEmpty());
    }

    @Test
    void skipsAnEventWhoseTransactionItCannotRead() {
        var client = new Client(null);

        handle(client, event("transaction-created"));

        assertTrue(client.upserts.isEmpty());
    }

    @Test
    void readsOneEventsTransactionWithReadTransaction() {
        var client = new Client(null, record());

        var read = StateMachines.readTransaction(client, event("transaction-created")).orElseThrow();

        assertEquals(TX, read.transaction().getUrn());
        assertNull(read.signal());
        assertFalse(client.queries.get(0).path("lifecycle").has("signals"));
        assertTrue(StateMachines.readTransaction(new Client(null), event("transaction-created")).isEmpty());
    }

    @Test
    void givesAConditionSignaledTransitionTheSignalReadWithItsTransaction() {
        var signal = new Signal().id(7L).created(T0).idempotencyKey("k7").source("indexer").waitKey("w1")
                .info(Map.of("urns", List.of("urn:a")));
        var seen = new ArrayList<Signal>();
        var signaled = StateMachine.<Void>define()
                .initial(go("start"))
                .state("start", s -> s.onConditionSignaled("c", Transition.staying((ctx, input) -> {
                    seen.add(input.signal());
                    return stay();
                })))
                .build();
        var client = new Client(signal, inState("start"));
        var event = event("condition-signaled.c.7").detail(Map.of("signalId", 7, "signalIdempotencyKey", "k7"));

        StateMachines.handleEvents(null, client, List.of(signaled), List.of(event));

        assertEquals(json("{'equal': [{'field': 'idempotencyKey', 'value': 'k7'}], 'limit': 1}").toString(),
                client.queries.get(0).at("/lifecycle/signals").toString());
        assertEquals(List.of(signal), seen);
        assertTrue(client.upserts.isEmpty());
    }

    @Test
    void givesNoSignalWhenTheEventDoesNotNameOne() {
        var seen = new ArrayList<Signal>();
        var signaled = StateMachine.<Void>define()
                .initial(go("start"))
                .state("start", s -> s.onConditionSignaled("c", Transition.staying((ctx, input) -> {
                    seen.add(input.signal());
                    return stay();
                })))
                .build();
        var client = new Client(new Signal().idempotencyKey("k7"), inState("start"));

        StateMachines.handleEvents(null, client, List.of(signaled), List.of(event("condition-signaled.c.7")));

        assertFalse(client.queries.get(0).path("lifecycle").has("signals"));
        assertEquals(1, seen.size());
        assertNull(seen.get(0));
    }

    @Test
    void takesATransactionsTypeFromItsUrn() {
        assertEquals(TYPE, StateMachines.rootOf(TX));
        assertEquals(TYPE, StateMachines.rootOf(TYPE));
        assertThrows(StateMachineException.class, () -> StateMachines.rootOf("tx1"));
        assertThrows(StateMachineException.class, () -> StateMachines.rootOf(null));
    }
}
