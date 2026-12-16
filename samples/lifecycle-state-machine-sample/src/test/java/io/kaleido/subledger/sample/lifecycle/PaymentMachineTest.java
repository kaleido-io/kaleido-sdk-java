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

package io.kaleido.subledger.sample.lifecycle;

import com.fasterxml.jackson.databind.JsonNode;
import io.kaleido.sdk.subledger.model.Event;
import io.kaleido.sdk.subledger.model.StateTransition;
import io.kaleido.sdk.subledger.model.Step;
import io.kaleido.sdk.subledger.model.Transaction;
import io.kaleido.sdk.subledger.statemachine.EvaluationContext;
import io.kaleido.sdk.subledger.statemachine.EvaluationResult;
import io.kaleido.sdk.subledger.statemachine.StateTransitionInfo;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static io.kaleido.subledger.sample.lifecycle.PaymentMachine.PAYMENT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Walks a payment through the machine without calling any service. */
class PaymentMachineTest {

    private static final String TYPE = "urn:kld:transactiontype=payment";
    private static final String TX = TYPE + ":transaction=pay-1";
    // The machine reads nothing beyond the transaction it is given.
    private static final EvaluationContext<Void> CTX = new EvaluationContext<>(null, query -> {
        throw new IllegalStateException("the payment machine does not read the subledger");
    });

    /** The payment as the subledger would return it in {@code accepted}, with the steps it has so far. */
    private static Transaction accepted(Step... steps) {
        return new Transaction().urn(TX).name("pay-1").transactionTypeUrn(TYPE)
                .status(Transaction.StatusEnum.ACTIVE).state("accepted").steps(List.of(steps))
                .stateTransitions(List.of(new StateTransition().to("accepted").info(
                        new StateTransitionInfo("initial", List.of("reserve", "settle"), List.of("settled")).toMap())));
    }

    private static Step step(String name, Step.StatusEnum status) {
        return new Step().urn(TX + ":step=" + name).name(name).status(status).labels(Map.of("state", "accepted"));
    }

    private static Event event(Event.EventTypeEnum type, String name, String subject) {
        return new Event().urn(TX + ":event=" + name).name(name).eventType(type).transactionTypeUrn(TYPE)
                .transactionUrn(TX).subjectUrn(subject);
    }

    private static Event outcomeOf(String step) {
        return event(Event.EventTypeEnum.STEP_OUTCOME, "step-outcome." + step, TX + ":step=" + step);
    }

    private static List<String> names(EvaluationResult result, String section) {
        var names = new ArrayList<String>();
        for (JsonNode entry : result.body().json().at("/lifecycle/" + section)) {
            entry.get("items").forEach(item -> names.add(item.path("name").asText()));
        }
        return names;
    }

    @Test
    void aNewPaymentIsAcceptedAndAskedToReserve() {
        var created = new Transaction().urn(TX).name("pay-1").transactionTypeUrn(TYPE)
                .status(Transaction.StatusEnum.ACTIVE);

        var result = PAYMENT.evaluate(CTX, created,
                event(Event.EventTypeEnum.TRANSACTION_CREATED, "transaction-created", TX)).orElseThrow();

        assertEquals("accepted", result.to());
        assertEquals(List.of("reserve"), names(result, "steps"));
        assertEquals(List.of("transaction-created.accepted"), names(result, "stateTransitions"));
    }

    @Test
    void aCompletedReserveAsksToSettleAndACompletedSettleSettlesThePayment() {
        var reserved = PAYMENT.evaluate(CTX, accepted(step("reserve", Step.StatusEnum.COMPLETED)),
                outcomeOf("reserve")).orElseThrow();

        assertEquals("accepted", reserved.to());
        assertEquals(List.of("settle"), names(reserved, "steps"));

        var settled = PAYMENT.evaluate(CTX, accepted(step("reserve", Step.StatusEnum.COMPLETED),
                step("settle", Step.StatusEnum.COMPLETED)), outcomeOf("settle")).orElseThrow();

        assertEquals("settled", settled.to());
        assertEquals("completed", settled.body().json().at("/lifecycle/transactionOutcomes/0/items/0/status").asText());
    }

    @Test
    void aFailedStepFailsThePaymentAndNamesTheStep() {
        var failed = PAYMENT.evaluate(CTX, accepted(step("reserve", Step.StatusEnum.FAILED)),
                outcomeOf("reserve")).orElseThrow();

        assertEquals("failed", failed.to());
        var outcome = failed.body().json().at("/lifecycle/transactionOutcomes/0/items/0");
        assertEquals("failed", outcome.get("status").asText());
        assertEquals("reserve failed", outcome.get("error").asText());
        assertTrue(names(failed, "steps").isEmpty());
    }

    @Test
    void theDiagramShowsThePaymentsStatesAndSteps() {
        assertEquals("""
                stateDiagram-v2
                    state "step failed" as stepFailed
                    [*] --> accepted
                    accepted --> settled: then
                    stepFailed --> failed: stepFailed.*
                    settled --> [*]
                    failed --> [*]
                    accepted: reserve<br/>settle""", PAYMENT.mermaid());
    }
}
