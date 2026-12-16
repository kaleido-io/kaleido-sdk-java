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

import com.fasterxml.jackson.databind.JsonNode;
import io.kaleido.sdk.subledger.BulkUpsertBuilder;
import io.kaleido.sdk.subledger.SectionSettings;
import io.kaleido.sdk.subledger.Section;
import io.kaleido.sdk.subledger.SubledgerClient;
import io.kaleido.sdk.subledger.UpdateStrategy;
import io.kaleido.sdk.subledger.model.AssetInput;
import io.kaleido.sdk.subledger.model.BalanceChangeInput;
import io.kaleido.sdk.subledger.model.ChainInput;
import io.kaleido.sdk.subledger.model.ChainTransactionInput;
import io.kaleido.sdk.subledger.model.TokenInput;
import io.kaleido.sdk.subledger.model.TransferInput;
import io.kaleido.workflowengine.sdk.handlers.EventProcessor;
import io.kaleido.workflowengine.sdk.handlers.RequestContext;
import io.kaleido.workflowengine.sdk.protocol.WSEventProcessorBatchRequest;
import io.kaleido.workflowengine.sdk.protocol.WSEventProcessorBatchResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * Indexes the {@code Transfer} events of one ERC-20 contract into the Subledger.
 *
 * <p>It receives batches of decoded EVM transactions from a workflow engine stream. For each
 * {@code Transfer(address,address,uint256)} of the contract it writes the chain transaction and
 * a token transfer with a balance change for each side, all in one bulk upsert for the batch.
 * The Subledger keeps the token's balance for each holder from those changes.
 *
 * <p>Every row is written with {@code create_or_ignore} under a name taken from the chain, so a
 * batch that is delivered again changes nothing.
 */
public class Erc20Indexer implements EventProcessor {

    static final String NAME = "erc20-indexer";
    static final String TRANSFER = "Transfer(address,address,uint256)";
    static final String ZERO_ADDRESS = "0x0000000000000000000000000000000000000000";

    private static final Logger log = LoggerFactory.getLogger(Erc20Indexer.class);
    private static final SectionSettings IGNORE_EXISTING = SectionSettings.of(UpdateStrategy.CREATE_OR_IGNORE);

    private final Erc20Config config;
    private final Function<String, SubledgerClient> subledger;

    /**
     * @param subledger a client for a request's auth reference, which is null outside a request
     */
    public Erc20Indexer(Erc20Config config, Function<String, SubledgerClient> subledger) {
        this.config = config;
        this.subledger = subledger;
    }

    @Override
    public String name() {
        return NAME;
    }

    /** Makes sure the asset, the chain and the token exist. Safe to run again. */
    public void setup() {
        subledger.apply(null).newBulkUpsertBuilder(IGNORE_EXISTING)
                .add(Section.REGISTRY_ASSETS, new AssetInput().name(config.symbol()).decimals(config.decimals()))
                .add(Section.BLOCKCHAIN_CHAINS,
                        new ChainInput().name(config.chain()).locator("eip155:" + config.chainId()))
                .add(Section.TOKEN_TOKENS, new TokenInput()
                        .name(config.name())
                        .chainUrn(config.chainUrn())
                        .standard("erc20")
                        .locator(config.contractAddress())
                        .decimals(config.decimals())
                        .symbol(config.symbol())
                        .assetUrn(config.symbol()))
                .addFinalizer(() -> log.info("Token {} on {} is ready", config.name(), config.chain()))
                .execute();
    }

    @Override
    public void eventProcessorBatch(RequestContext reqContext, WSEventProcessorBatchResult result,
            WSEventProcessorBatchRequest batch) {
        var builder = subledger.apply(batch.authRef()).newBulkUpsertBuilder(IGNORE_EXISTING);
        var events = batch.events() == null ? 0 : batch.events().size();
        for (var i = 0; i < events; i++) {
            index(builder, batch.events().get(i).data());
        }
        log.info("Batch of {} transactions: writing {} rows", events, builder.count());
        builder.execute();
    }

    /** Adds what one decoded EVM transaction holds for the contract. */
    void index(BulkUpsertBuilder builder, JsonNode tx) {
        if (tx == null || !tx.path("decodedEvents").isArray()) {
            return;
        }
        var hash = tx.path("transactionHash").asText();
        var block = tx.path("block").path("number").asText();
        var txIndex = tx.path("receipt").path("transactionIndex").asText("0");

        for (var event : tx.get("decodedEvents")) {
            if (!TRANSFER.equals(event.path("signature").asText())
                    || !config.contractAddress().equals(event.path("address").asText().toLowerCase(Locale.ROOT))) {
                continue;
            }
            var from = event.path("data").path("from").asText().toLowerCase(Locale.ROOT);
            var to = event.path("data").path("to").asText().toLowerCase(Locale.ROOT);
            var value = event.path("data").path("value").asText();

            // A mint has no sender and a burn no receiver; a transfer to oneself moves nothing.
            var changes = new ArrayList<BalanceChangeInput>();
            if (from.equals(to)) {
                changes.add(new BalanceChangeInput().holder(from).amount("0"));
            } else {
                if (!ZERO_ADDRESS.equals(from)) {
                    changes.add(new BalanceChangeInput().holder(from).amount("-" + value));
                }
                if (!ZERO_ADDRESS.equals(to)) {
                    changes.add(new BalanceChangeInput().holder(to).amount(value));
                }
            }

            builder.add(Section.BLOCKCHAIN_TRANSACTIONS, config.chain(), new ChainTransactionInput()
                    .name(hash)
                    .source(NAME)
                    .info(Map.of("blockNumber", block)));
            builder.add(Section.TOKEN_TRANSFERS, config.name(), new TransferInput()
                    .name(block + "/" + txIndex + "/" + event.path("logIndex").asText())
                    .timestamp(tx.path("block").path("timestamp").asText())
                    .originUrn(config.transactionUrn(hash))
                    .balanceChanges(changes));
        }
    }
}
