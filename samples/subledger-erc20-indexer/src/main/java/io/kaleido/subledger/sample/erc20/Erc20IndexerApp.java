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

package io.kaleido.subledger.sample.erc20;

import io.kaleido.sdk.subledger.SubledgerClient;
import io.kaleido.workflowengine.sdk.client.WorkflowEngineClient;

/**
 * Runs the indexer as a workflow engine provider. The connection details and the
 * {@code subledger} service binding come from the file named by {@code KALEIDO_CONFIG_FILE}.
 */
public final class Erc20IndexerApp {

    private Erc20IndexerApp() {
    }

    public static void main(String[] args) throws Exception {
        var client = WorkflowEngineClient.fromConfigFile();
        var indexer = new Erc20Indexer(Erc20Config.fromEnv(), authRef -> new SubledgerClient(
                client.getServiceClientOptions(SubledgerClient.DEFAULT_BINDING, authRef)));

        indexer.setup();

        client.registerHandler(indexer);
        Runtime.getRuntime().addShutdownHook(new Thread(client::stop));
        client.connect();
        client.waitStopped();
    }
}
