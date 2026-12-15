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
import com.fasterxml.jackson.databind.ObjectMapper;
import io.kaleido.sdk.subledger.BulkUpsertBuilder;
import io.kaleido.sdk.subledger.SectionSettings;
import io.kaleido.sdk.subledger.UpdateStrategy;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class Erc20IndexerTest {

    private static final String CONTRACT = "0x00000000000000000000000000000000000000c1";
    private static final String ALICE = "0x00000000000000000000000000000000000000a1";
    private static final String BOB = "0x00000000000000000000000000000000000000b2";

    private final Erc20Config config = Erc20Config.from(Map.of("ERC20_CONTRACT_ADDRESS", CONTRACT.toUpperCase(),
            "ERC20_NAME", "usdc", "ERC20_SYMBOL", "USDC", "ERC20_DECIMALS", "6", "ERC20_CHAIN", "besu"));
    private final Erc20Indexer indexer = new Erc20Indexer(config, authRef -> null);
    // A builder is enough to see what would be sent; nothing is sent without execute().
    private final BulkUpsertBuilder builder =
            new BulkUpsertBuilder(null, SectionSettings.of(UpdateStrategy.CREATE_OR_IGNORE));

    private static JsonNode tx(String hash, String... events) throws Exception {
        return new ObjectMapper().readTree("""
                {"transactionHash": "%s",
                 "block": {"number": "100", "timestamp": "2026-01-01T00:00:00Z"},
                 "receipt": {"transactionIndex": "3"},
                 "decodedEvents": [%s]}""".formatted(hash, String.join(",", events)));
    }

    private static String transfer(String contract, int logIndex, String from, String to, String value) {
        return """
                {"signature": "Transfer(address,address,uint256)", "address": "%s", "logIndex": %d,
                 "data": {"from": "%s", "to": "%s", "value": "%s"}}""".formatted(contract, logIndex, from, to, value);
    }

    @Test
    void aTransferMovesTheAmountFromOneHolderToTheOther() throws Exception {
        indexer.index(builder, tx("0xaaa", transfer(CONTRACT, 7, ALICE, BOB, "250")));

        var body = builder.toBulkUpsert().json();
        var transaction = body.at("/blockchain/transactions/0");
        assertEquals("besu", transaction.get("chainUrn").asText());
        assertEquals("0xaaa", transaction.at("/items/0/name").asText());

        var transfers = body.at("/token/transfers/0");
        assertEquals("usdc", transfers.get("tokenUrn").asText());
        assertEquals("create_or_ignore", transfers.get("updateStrategy").asText());
        var transfer = transfers.at("/items/0");
        assertEquals("100/3/7", transfer.get("name").asText());
        assertEquals("urn:kld:chain=besu:transaction=0xaaa", transfer.get("originUrn").asText());
        assertEquals(List.of(ALICE, BOB), transfer.get("balanceChanges").findValuesAsText("holder"));
        assertEquals(List.of("-250", "250"), transfer.get("balanceChanges").findValuesAsText("amount"));
    }

    @Test
    void aMintOrBurnChangesOneBalance() throws Exception {
        indexer.index(builder, tx("0xbbb",
                transfer(CONTRACT, 0, Erc20Indexer.ZERO_ADDRESS, ALICE, "1000"),
                transfer(CONTRACT, 1, ALICE, Erc20Indexer.ZERO_ADDRESS, "400")));

        var items = builder.toBulkUpsert().json().at("/token/transfers/0/items");
        assertEquals(List.of(ALICE), items.get(0).get("balanceChanges").findValuesAsText("holder"));
        assertEquals(List.of("1000"), items.get(0).get("balanceChanges").findValuesAsText("amount"));
        assertEquals(List.of("-400"), items.get(1).get("balanceChanges").findValuesAsText("amount"));
        // Both transfers are from one transaction, which is written once.
        assertEquals(1, builder.toBulkUpsert().json().at("/blockchain/transactions/0/items").size());
        assertEquals(3, builder.count());
    }

    @Test
    void otherContractsAndEventsAreSkipped() throws Exception {
        indexer.index(builder, tx("0xccc",
                transfer("0x00000000000000000000000000000000000000ff", 0, ALICE, BOB, "1"),
                "{\"signature\": \"Approval(address,address,uint256)\", \"address\": \"" + CONTRACT + "\"}"));
        indexer.index(builder, new ObjectMapper().readTree("{\"transactionHash\": \"0xddd\"}"));

        assertFalse(builder.hasUpdates());
    }

    @Test
    void theSameTransferDeliveredTwiceIsOneRow() throws Exception {
        var delivered = tx("0xeee", transfer(CONTRACT, 2, ALICE, BOB, "5"));
        indexer.index(builder, delivered);
        indexer.index(builder, delivered);

        assertEquals(2, builder.count());
        assertEquals(2, builder.toBulkUpsert().json().at("/token/transfers/0/items/0/balanceChanges").size());
    }
}
