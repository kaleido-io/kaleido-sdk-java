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

import io.kaleido.sdk.core.JSON;
import io.kaleido.sdk.subledger.SubledgerClient;
import io.kaleido.sdk.subledger.model.Event;
import io.kaleido.sdk.subledger.statemachine.StateMachines;
import io.kaleido.workflowengine.sdk.app.EventProcessorDef;
import io.kaleido.workflowengine.sdk.client.WorkflowEngineClient;

import java.util.List;

/**
 * Runs the payment machine as a workflow engine event processor. Point a stream of the
 * transaction type's lifecycle events at the {@code payments} handler; each batch is read,
 * evaluated and written through the {@code subledger} service binding, as the user behind the
 * batch. The connection details come from the file named by {@code KALEIDO_CONFIG_FILE}.
 */
public final class PaymentLifecycleApp {

    static final String HANDLER = "payments";

    private PaymentLifecycleApp() {
    }

    public static void main(String[] args) throws Exception {
        var client = WorkflowEngineClient.fromConfigFile()
                .eventProcessor(HANDLER, EventProcessorDef.of((ctx, events) -> {
                    var subledger = new SubledgerClient(ctx.getServiceClientOptions(SubledgerClient.DEFAULT_BINDING));
                    StateMachines.handleEvents(null, subledger, List.of(PaymentMachine.PAYMENT),
                            events.stream().map(event -> JSON.MAPPER.convertValue(event.data(), Event.class)).toList());
                }));

        Runtime.getRuntime().addShutdownHook(new Thread(client::stop));
        client.start();
        client.waitStopped();
    }
}
