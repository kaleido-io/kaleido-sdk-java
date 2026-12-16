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
import io.kaleido.sdk.subledger.Query;
import io.kaleido.sdk.subledger.Section;
import io.kaleido.sdk.subledger.SubledgerReader;
import io.kaleido.sdk.subledger.SubledgerWriter;
import io.kaleido.sdk.subledger.model.Event;
import io.kaleido.sdk.subledger.model.Signal;
import io.kaleido.sdk.subledger.model.Transaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Optional;

/**
 * Runs state machines over the lifecycle events a stream delivers.
 *
 * <pre>{@code
 * // In a workflow engine event processor, for each batch:
 * var subledger = new SubledgerClient(ctx.getServiceClientOptions("subledger"));
 * StateMachines.handleEvents(null, subledger, List.of(payment), events);
 * }</pre>
 */
public final class StateMachines {

    private static final Logger log = LoggerFactory.getLogger(StateMachines.class);
    private static final String URN_PREFIX = "urn:kld:";

    private StateMachines() {
    }

    /**
     * An event's transaction, as read for its evaluation.
     *
     * @param transaction the transaction with its children
     * @param signal      for a {@code condition-signaled} event, the signal it reports; null otherwise
     */
    public record ReadTransaction(Transaction transaction, Signal signal) {
    }

    /**
     * For each event in order that one of the machines handles: reads its transaction, evaluates
     * it with the first machine whose transaction filter accepts the transaction, and writes
     * the result. An event whose transaction is not found, or that no machine's filter accepts,
     * is skipped.
     *
     * <p>A failed read or write, or a transition that throws, ends the batch there: the events
     * before it are written and those after it are not evaluated, so the caller should let the
     * failure reach the host, which delivers the batch again. Evaluating an event a second time
     * writes the same rows, which the subledger ignores.
     *
     * @param config    the handler's config, given to the machines' functions; may be null
     * @param subledger reads the transactions and writes the results, such as a {@code SubledgerClient}
     * @param <C>       the type of the handler's config
     * @param <S>       a client that both reads and writes
     */
    public static <C, S extends SubledgerReader & SubledgerWriter> void handleEvents(C config, S subledger,
            List<? extends StateMachine<C>> machines, List<Event> events) {
        var ctx = new EvaluationContext<C>(config, subledger);
        for (var event : events) {
            if (machines.stream().noneMatch(machine -> machine.handles(event))) {
                continue;
            }
            var read = readTransaction(subledger, event).orElse(null);
            if (read == null) {
                log.warn("{} not found; skipping {}", event.getTransactionUrn(), event.getName());
                continue;
            }
            var transaction = read.transaction();
            var machine = machines.stream().filter(m -> m.accepts(transaction)).findFirst().orElse(null);
            if (machine == null) {
                log.warn("No state machine drives {}; skipping {}", transaction.getUrn(), event.getName());
                continue;
            }
            var result = machine.evaluate(ctx, transaction, event, read.signal()).orElse(null);
            if (result != null) {
                log.info("{} {}: {} -> {}", transaction.getName(), event.getName(),
                        result.from() == null ? "(new)" : result.from(), result.to());
                subledger.bulkUpsert(result.body());
            }
        }
    }

    /**
     * Reads an event's transaction with its children and, for a {@code condition-signaled}
     * event, the signal it reports, in one query.
     *
     * @return the transaction, or empty when the subledger has none with the event's {@code transactionUrn}
     */
    public static Optional<ReadTransaction> readTransaction(SubledgerReader subledger, Event event) {
        var query = new BulkQuery()
                .query(Section.LIFECYCLE_TRANSACTIONS, rootOf(event.getTransactionUrn()),
                        Query.create().eq("urn", event.getTransactionUrn()).limit(1))
                .includeChildren(true);
        var signalKey = event.getDetail() == null ? null : event.getDetail().get("signalIdempotencyKey");
        var signaled = event.getEventType() == Event.EventTypeEnum.CONDITION_SIGNALED
                && signalKey instanceof String key && !key.isEmpty();
        if (signaled) {
            query.query(Section.LIFECYCLE_SIGNALS, Query.create().eq("idempotencyKey", signalKey).limit(1));
        }
        var result = subledger.bulkQuery(query);
        var transactions = result.items(Section.LIFECYCLE_TRANSACTIONS);
        if (transactions.isEmpty()) {
            return Optional.empty();
        }
        var signals = signaled ? result.items(Section.LIFECYCLE_SIGNALS) : List.<Signal>of();
        return Optional.of(new ReadTransaction(transactions.get(0), signals.isEmpty() ? null : signals.get(0)));
    }

    /** The first component of a URN, as a URN of its own: a transaction's type. */
    static String rootOf(String urn) {
        if (urn == null || !urn.startsWith(URN_PREFIX) || urn.length() == URN_PREFIX.length()) {
            throw new StateMachineException("Not a URN: " + urn);
        }
        var end = urn.indexOf(':', URN_PREFIX.length());
        return end < 0 ? urn : urn.substring(0, end);
    }
}
