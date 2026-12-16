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

package io.kaleido.sdk.subledger;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import io.kaleido.sdk.core.JSON;
import io.kaleido.sdk.core.http.ServiceClientException;
import io.kaleido.sdk.subledger.model.AccountInput;
import io.kaleido.sdk.subledger.model.AssetInput;
import io.kaleido.sdk.subledger.model.BookInput;
import io.kaleido.sdk.subledger.model.HoldInput;
import io.kaleido.sdk.subledger.model.HoldReleaseInput;
import io.kaleido.sdk.subledger.model.JournalEntryInput;
import io.kaleido.sdk.subledger.model.LegInput;
import io.kaleido.sdk.subledger.model.PartyInput;
import io.kaleido.sdk.subledger.model.PostingInput;
import io.kaleido.sdk.subledger.model.SignalInput;
import io.kaleido.sdk.subledger.model.StepInput;
import io.kaleido.sdk.subledger.model.StepStartInput;
import io.kaleido.sdk.subledger.model.TransactionInput;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static io.kaleido.sdk.subledger.FakeSubledger.ok;
import static io.kaleido.sdk.subledger.FakeSubledger.status;
import static org.junit.jupiter.api.Assertions.*;

class BulkUpsertBuilderTest {

    private static final AssetInput USD = new AssetInput().name("USD").decimals(2);
    private static final LegInput LEG = new LegInput().transactionUrn("tx1").name("main").assetUrn("USD")
            .amount("100").fromUrn("alice").toUrn("bob");

    private final FakeSubledger subledger = new FakeSubledger();
    private final BulkUpsertBuilder b = subledger.client()
            .newBulkUpsertBuilder(SectionSettings.of(UpdateStrategy.CREATE_OR_IGNORE));

    private static JsonNode json(String json) {
        try {
            return JSON.MAPPER.readTree(json);
        } catch (JsonProcessingException e) {
            throw new AssertionError(e);
        }
    }

    private static HoldInput hold(String name) {
        return new HoldInput().name(name).accountUrn("a1").assetUrn("USD").amount("100");
    }

    private static StepInput step(String transaction) {
        return new StepInput().transactionUrn(transaction).name("s");
    }

    @Test
    void buildsTheBodyOfATransferAccept() {
        var accept = subledger.client().newBulkUpsertBuilder(
                SectionSettings.of(UpdateStrategy.CREATE_ONLY, LabelStrategy.CREATE_OR_IGNORE));
        accept.configure(Section.LIFECYCLE_TRANSACTIONS, SectionSettings.NONE.withOptions(ReturnOptions.ROWS))
                .add(Section.LIFECYCLE_TRANSACTIONS, "td-transfer",
                        new TransactionInput().name("tx1").labels(Map.of("uetr", "demo-uetr-tx1")))
                .add(Section.LIFECYCLE_LEGS, "td-transfer", LEG);

        assertEquals(json("""
                {"lifecycle": {
                  "transactions": [{
                    "transactionTypeUrn": "td-transfer",
                    "updateStrategy": "create_only",
                    "labelStrategy": "create_or_ignore",
                    "options": {"returnRows": true},
                    "items": [{"name": "tx1", "labels": {"uetr": "demo-uetr-tx1"}}]
                  }],
                  "legs": [{
                    "transactionTypeUrn": "td-transfer",
                    "updateStrategy": "create_only",
                    "labelStrategy": "create_or_ignore",
                    "items": [{"transactionUrn": "tx1", "name": "main", "assetUrn": "USD", "amount": "100",
                               "fromUrn": "alice", "toUrn": "bob"}]
                  }]
                }}"""), accept.toBulkUpsert().json());
        assertEquals(2, accept.count());
    }

    @Test
    void writesOneEntryPerRootAndASingleEntryForASectionWithoutOne() {
        b.add(Section.ACCOUNTING_BOOKS, new BookInput().name("b1"));
        b.add(Section.ACCOUNTING_HOLDS, "b1", hold("h1"));
        b.add(Section.ACCOUNTING_HOLDS, "b2", hold("h1"));
        b.add(Section.ACCOUNTING_HOLDS, "b1", hold("h2"));

        var accounting = b.toBulkUpsert().json().get("accounting");
        assertEquals(json("{\"updateStrategy\":\"create_or_ignore\",\"items\":[{\"name\":\"b1\"}]}"),
                accounting.get("books"));
        assertEquals(List.of("b1", "b2"), accounting.get("holds").findValuesAsText("bookUrn"));
        assertEquals(List.of("h1", "h2"), accounting.get("holds").get(0).get("items").findValuesAsText("name"));
        assertEquals(List.of("h1"), accounting.get("holds").get(1).get("items").findValuesAsText("name"));
        assertEquals(4, b.count());
    }

    @Test
    void configuredSettingsOverrideTheDefaultsFieldByField() {
        var party = new PartyInput().name("p").type("bank");
        b.addAll(Section.REGISTRY_ASSETS, List.of(USD)).addAll(Section.REGISTRY_PARTIES, List.of(party));
        b.configure(Section.REGISTRY_ASSETS,
                SectionSettings.of(UpdateStrategy.CREATE_ONLY).withOptions(ReturnOptions.ROWS));
        b.configure(Section.REGISTRY_ASSETS, SectionSettings.of(UpdateStrategy.CREATE_ONLY));

        assertEquals(json("""
                {"assets": {"updateStrategy": "create_only", "options": {"returnRows": true},
                            "items": [{"name": "USD", "decimals": 2}]},
                 "parties": {"updateStrategy": "create_or_ignore", "items": [{"name": "p", "type": "bank"}]}}"""),
                b.toBulkUpsert().json().get("registry"));

        var conflict = assertThrows(IllegalArgumentException.class,
                () -> b.configure(Section.REGISTRY_ASSETS, SectionSettings.of(UpdateStrategy.CREATE_OR_REPLACE)));
        assertEquals("Conflicting updateStrategy for registry.assets", conflict.getMessage());
    }

    @Test
    void anItemAddedWithItsOwnUpdateStrategyLeavesTheOthersAlone() {
        b.add(Section.ACCOUNTING_HOLDS, "b1", hold("h1"));
        b.add(Section.ACCOUNTING_HOLDS, "b1", hold("h2"), UpdateStrategy.CREATE_OR_REPLACE);
        b.add(Section.ACCOUNTING_HOLDS, "b1", hold("h3"));
        b.add(Section.ACCOUNTING_HOLDS, "b1", hold("h4"), UpdateStrategy.CREATE_OR_REPLACE, DuplicateStrategy.SKIP);
        b.add(Section.ACCOUNTING_HOLDS, "b2", hold("h1"));
        b.add(Section.ACCOUNTING_HOLDS, "b1", hold("h5"), UpdateStrategy.CREATE_OR_IGNORE);

        var holds = b.toBulkUpsert().json().at("/accounting/holds");
        assertEquals(List.of("b1", "b1", "b2"), holds.findValuesAsText("bookUrn"));
        assertEquals(List.of("create_or_ignore", "create_or_replace", "create_or_ignore"),
                holds.findValuesAsText("updateStrategy"));
        assertEquals(List.of("h1", "h3", "h5"), holds.get(0).get("items").findValuesAsText("name"));
        assertEquals(List.of("h2", "h4"), holds.get(1).get("items").findValuesAsText("name"));
        assertEquals(6, b.count());
    }

    @Test
    void aRowHasOneUpdateStrategy() {
        b.add(Section.ACCOUNTING_HOLDS, "b1", hold("h1"), UpdateStrategy.CREATE_OR_REPLACE);
        b.add(Section.ACCOUNTING_HOLDS, "b1", hold("h2"));

        // Without a strategy, a repeat joins the row as it is held.
        b.add(Section.ACCOUNTING_HOLDS, "b1", hold("h1").labels(Map.of("a", "1")));
        b.add(Section.ACCOUNTING_HOLDS, "b1", hold("h1"), UpdateStrategy.CREATE_OR_REPLACE, DuplicateStrategy.REPLACE);
        assertThrows(IllegalArgumentException.class,
                () -> b.add(Section.ACCOUNTING_HOLDS, "b1", hold("h1"), UpdateStrategy.CREATE_ONLY));
        assertThrows(IllegalArgumentException.class,
                () -> b.add(Section.ACCOUNTING_HOLDS, "b1", hold("h2"), UpdateStrategy.CREATE_ONLY));

        var holds = b.toBulkUpsert().json().at("/accounting/holds");
        assertEquals(List.of("create_or_replace", "create_or_ignore"), holds.findValuesAsText("updateStrategy"));
        assertFalse(holds.get(0).get("items").get(0).has("labels"));
        assertEquals(2, b.count());
    }

    @Test
    void aSectionWithoutARootHasOneUpdateStrategyForTheRequest() {
        var failure = assertThrows(IllegalArgumentException.class, () -> b.addRaw(Section.REGISTRY_ASSETS, null,
                List.of(USD), UpdateStrategy.CREATE_ONLY, DuplicateStrategy.MERGE));
        assertTrue(failure.getMessage().contains("configure"), failure.getMessage());
        assertFalse(b.hasUpdates());
    }

    @Test
    void theDuplicateStrategyDecidesWhatHappensToARepeatOfARow() {
        b.addAll(Section.LIFECYCLE_STEPS, "tt", List.of(step("tx1").labels(Map.of("a", "1"))));
        b.addAll(Section.LIFECYCLE_STEP_STARTS, "tt",
                List.of(new StepStartInput().stepUrn("tx1:s").info(Map.of("n", 1))));
        b.addAll(Section.LIFECYCLE_STEPS, "tt", List.of(step("tx1").labels(Map.of("b", "2")), step("tx2")));
        b.add(Section.LIFECYCLE_STEPS, "tt", step("tx2").labels(Map.of("c", "3")), DuplicateStrategy.SKIP);
        b.add(Section.LIFECYCLE_STEP_STARTS, "tt", new StepStartInput().stepUrn("tx1:s"), DuplicateStrategy.REPLACE);

        var lifecycle = b.toBulkUpsert().json().get("lifecycle");
        assertEquals(json("""
                [{"transactionUrn": "tx1", "name": "s", "labels": {"a": "1", "b": "2"}},
                 {"transactionUrn": "tx2", "name": "s"}]"""), lifecycle.get("steps").get(0).get("items"));
        assertEquals(json("[{\"stepUrn\": \"tx1:s\"}]"), lifecycle.get("stepStarts").get(0).get("items"));
        assertEquals(3, b.count());
    }

    @Test
    void theSameNameUnderAnotherRootOrParentIsAnotherRow() {
        b.addAll(Section.ACCOUNTING_ACCOUNTS, "b1", List.of(
                new AccountInput().name("alice"),
                new AccountInput().name("alice").parentAccountUrn("deposits"),
                new AccountInput().name("alice")));
        b.addAll(Section.ACCOUNTING_ACCOUNTS, "b2", List.of(new AccountInput().name("alice")));

        assertEquals(3, b.count());
    }

    @Test
    void signalsAreIdentifiedByIdempotencyKeyAndEndingsByTheRowTheyEnd() {
        b.addAll(Section.LIFECYCLE_SIGNALS, List.of(
                new SignalInput().idempotencyKey("k1").waitKey("w"),
                new SignalInput().idempotencyKey("k1").waitKey("w"),
                new SignalInput().idempotencyKey("k2").waitKey("w")));
        b.addAll(Section.ACCOUNTING_HOLD_RELEASES, "b1",
                List.of(new HoldReleaseInput().holdUrn("h1"), new HoldReleaseInput().holdUrn("h1")));

        assertEquals(3, b.count());
    }

    @Test
    void aMergeDoesNotChangeTheItemThatWasAdded() {
        var first = new AssetInput().name("USD");
        b.addAll(Section.REGISTRY_ASSETS, List.of(first));
        var sent = b.toBulkUpsert();
        b.addAll(Section.REGISTRY_ASSETS, List.of(new AssetInput().name("USD").decimals(2)));

        assertEquals(new AssetInput().name("USD"), first);
        assertFalse(sent.json().toString().contains("decimals"));
        assertTrue(b.toBulkUpsert().json().toString().contains("decimals"));
    }

    @Test
    void aSectionNeedsItsRootAndOnlyWritableSectionsAreAccepted() {
        // The typed methods take a root exactly when the section has one; addRaw checks it as it runs.
        assertThrows(IllegalArgumentException.class, () -> b.addRaw(Section.ACCOUNTING_HOLDS, null,
                List.of(hold("h1")), null, DuplicateStrategy.MERGE));
        assertThrows(IllegalArgumentException.class, () -> b.addRaw(Section.REGISTRY_ASSETS, "b1",
                List.of(USD), null, DuplicateStrategy.MERGE));
        assertThrows(IllegalArgumentException.class,
                () -> b.addAll(Section.ACCOUNTING_POSITIONS, "b1", List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> subledger.client().newBulkUpsertBuilder(SectionSettings.NONE));
        assertFalse(b.hasUpdates());
    }

    @Test
    void executeSendsTheBodyRunsFinalizersAndKeepsConfiguration() {
        subledger.answer = request -> ok("{\"registry\":{\"assets\":{\"created\":[\"urn:kld:asset=USD\"]}}}");
        var finalized = new ArrayList<String>();
        b.configure(Section.REGISTRY_ASSETS, SectionSettings.of(UpdateStrategy.CREATE_ONLY))
                .addAll(Section.REGISTRY_ASSETS, List.of(USD))
                .addFinalizer(() -> finalized.add("done"));

        var result = b.execute().orElseThrow();
        assertEquals(List.of(), result.rows(Section.REGISTRY_ASSETS));

        assertEquals(List.of("urn:kld:asset=USD"), result.entries(Section.REGISTRY_ASSETS).get(0).created());
        assertEquals(List.of("done"), finalized);
        assertFalse(b.hasUpdates());

        b.addAll(Section.REGISTRY_ASSETS, List.of(new AssetInput().name("EUR").decimals(2)));
        b.execute();

        assertEquals(List.of(
                "PUT /api/v1/bulk {\"registry\":{\"assets\":{\"items\":[{\"decimals\":2,\"name\":\"USD\"}],"
                        + "\"updateStrategy\":\"create_only\"}}}",
                "PUT /api/v1/bulk {\"registry\":{\"assets\":{\"items\":[{\"decimals\":2,\"name\":\"EUR\"}],"
                        + "\"updateStrategy\":\"create_only\"}}}"), subledger.sent());
        assertEquals(List.of("done"), finalized);
    }

    @Test
    void executeWithNothingToSendOnlyRunsTheFinalizers() {
        var finalized = new ArrayList<String>();
        b.addFinalizer(() -> finalized.add("done"));

        assertTrue(b.execute().isEmpty());
        assertEquals(List.of(), subledger.sent());
        assertEquals(List.of("done"), finalized);
    }

    @Test
    void aMergeReplacesAListRatherThanJoiningIt() {
        var entry = new JournalEntryInput().name("wire-42").type("deposit").postings(List.of(
                new PostingInput().accountUrn("cash").amount("100"),
                new PostingInput().accountUrn("alice").amount("100")));
        b.add(Section.ACCOUNTING_JOURNAL_ENTRIES, "primary", entry);
        b.add(Section.ACCOUNTING_JOURNAL_ENTRIES, "primary", entry.labels(Map.of("a", "1")));

        var item = b.toBulkUpsert().json().at("/accounting/journalEntries/0/items/0");
        assertEquals(2, item.get("postings").size());
        assertEquals("1", item.at("/labels/a").asText());
        assertEquals(1, b.count());
    }

    @Test
    void itemsOfAnotherTypeCanBeAddedAsJson() {
        b.addRaw(Section.REGISTRY_ASSETS, null, List.of(Map.of("name", "USD", "newField", true)), null,
                DuplicateStrategy.MERGE);
        b.add(Section.REGISTRY_ASSETS, USD);

        assertEquals(json("[{\"name\":\"USD\",\"newField\":true,\"decimals\":2}]"),
                b.toBulkUpsert().json().at("/registry/assets/items"));
        assertThrows(IllegalArgumentException.class, () -> b.addRaw(Section.REGISTRY_ASSETS, null,
                List.of("USD"), null, DuplicateStrategy.MERGE));
    }

    @Test
    void anItemNeedsTheFieldThatNamesItsRow() {
        var failure = assertThrows(IllegalArgumentException.class,
                () -> b.add(Section.ACCOUNTING_ACCOUNTS, "b1", new AccountInput().parentAccountUrn("deposits")));
        assertEquals("an item of accounting.accounts has no name", failure.getMessage());
        assertFalse(b.hasUpdates());
    }

    @Test
    void configurationCanBeCleared() {
        b.configure(Section.REGISTRY_ASSETS, SectionSettings.of(UpdateStrategy.CREATE_ONLY));
        b.clearConfiguration(Section.REGISTRY_ASSETS)
                .configure(Section.REGISTRY_ASSETS, SectionSettings.of(UpdateStrategy.CREATE_OR_REPLACE));
        b.add(Section.REGISTRY_ASSETS, USD);
        assertEquals("create_or_replace", b.toBulkUpsert().json().at("/registry/assets/updateStrategy").asText());

        b.clearConfiguration();
        assertEquals("create_or_ignore", b.toBulkUpsert().json().at("/registry/assets/updateStrategy").asText());
        assertThrows(NullPointerException.class, () -> b.configure(Section.REGISTRY_ASSETS, null));
    }

    @Test
    void autoFlushSendsALongListInRequestsOfTheFlushSizeAndReturnsResults() {
        subledger.answer = request -> ok("{\"registry\":{\"assets\":{\"created\":[\"u\"]}}}");
        var flushed = new ArrayList<Integer>();
        var auto = b.autoFlush(2).onFlush(result -> flushed.add(result.entries(Section.REGISTRY_ASSETS).size()));

        auto.addAll(Section.REGISTRY_ASSETS, List.of(new AssetInput().name("A"), new AssetInput().name("B"),
                new AssetInput().name("C"), new AssetInput().name("D"), new AssetInput().name("E")));

        assertEquals(2, subledger.requests.size());
        subledger.requests.forEach(request -> assertEquals(2, request.body().at("/registry/assets/items").size()));
        assertEquals(List.of("u"), auto.execute().orElseThrow().entries(Section.REGISTRY_ASSETS).get(0).created());
        assertTrue(auto.execute().isEmpty());
        assertEquals(List.of(1, 1, 1), flushed);
        assertEquals(5, auto.flushedCount());
    }

    @Test
    void autoFlushCountsRowsAsSentWhenAFinalizerThrows() {
        var auto = b.autoFlush(2).addFinalizer(() -> {
            throw new IllegalStateException("finalizer");
        });
        auto.add(Section.REGISTRY_ASSETS, new AssetInput().name("A"));

        assertThrows(IllegalStateException.class, () -> auto.add(Section.REGISTRY_ASSETS, new AssetInput().name("B")));

        assertEquals(1, subledger.requests.size());
        assertEquals(2, auto.flushedCount());
        assertEquals(2, auto.totalCount());
    }

    @Test
    void anAddAllStopsAtAFailedFlushAndCanBeRetriedWhole() {
        var assets = List.of(new AssetInput().name("A"), new AssetInput().name("B"), new AssetInput().name("C"),
                new AssetInput().name("D"), new AssetInput().name("E"));
        var auto = b.autoFlush(2);
        subledger.answer = request -> subledger.requests.size() == 2 ? status(503, "unavailable") : ok("{}");

        var failure = assertThrows(BulkUpsertFailedException.class, () -> auto.addAll(Section.REGISTRY_ASSETS, assets));

        // A and B are written, C and D are in the exception, and E was never added.
        assertEquals(List.of("C", "D"), failure.upsert().json().at("/registry/assets/items").findValuesAsText("name"));
        assertEquals(2, auto.flushedCount());
        assertEquals(2, auto.totalCount());

        auto.addAll(Section.REGISTRY_ASSETS, assets).execute();
        assertEquals(5, subledger.requests.size());
        assertEquals(7, auto.flushedCount());
    }

    @Test
    void aDetachedBuilderCollectsRowsAndRefusesToSendThem() {
        var detached = BulkUpsertBuilder.detached(SectionSettings.of(UpdateStrategy.CREATE_OR_IGNORE));
        detached.add(Section.REGISTRY_ASSETS, USD);

        assertThrows(IllegalStateException.class, detached::execute);

        assertEquals(1, detached.count());
        assertEquals("USD", detached.toBulkUpsert().json().at("/registry/assets/items/0/name").asText());
        assertTrue(subledger.requests.isEmpty());
    }

    @Test
    void aBuilderSendsThroughAnyWriter() {
        var sent = new ArrayList<BulkUpsert>();
        SubledgerWriter writer = upsert -> {
            sent.add(upsert);
            return null;
        };

        var result = new BulkUpsertBuilder(writer, SectionSettings.of(UpdateStrategy.CREATE_OR_IGNORE))
                .add(Section.REGISTRY_ASSETS, USD)
                .execute();

        assertTrue(result.isEmpty());
        assertEquals(1, sent.get(0).size());
    }

    @Test
    void aFailedFlushHandsBackTheRowsItDidNotWrite() {
        var auto = b.autoFlush(2);
        auto.add(Section.REGISTRY_ASSETS, new AssetInput().name("A"));
        subledger.answer = request -> status(503, "unavailable");

        var failure = assertThrows(BulkUpsertFailedException.class,
                () -> auto.add(Section.REGISTRY_ASSETS, new AssetInput().name("B")));

        assertEquals(List.of("A", "B"), failure.upsert().json().at("/registry/assets/items").findValuesAsText("name"));
        assertTrue(failure.retryable());
        assertEquals(0, auto.totalCount());

        subledger.answer = request -> ok("{}");
        subledger.client().bulkUpsert(failure.upsert());
        assertEquals(subledger.requests.get(0).body(), subledger.requests.get(1).body());
    }

    @Test
    void aFinalizerCanFillTheBuilderAgain() {
        b.add(Section.REGISTRY_ASSETS, USD).addFinalizer(() -> b.add(Section.REGISTRY_ASSETS, new AssetInput().name("EUR")));

        b.execute();

        assertEquals(1, b.count());
        assertTrue(b.toBulkUpsert().json().toString().contains("EUR"));
    }

    @Test
    void everyFinalizerRunsWhenOneThrowsAndTheFailureIsThrownAfterwards() {
        var finalized = new ArrayList<String>();
        b.add(Section.REGISTRY_ASSETS, USD)
                .addFinalizer(() -> {
                    throw new IllegalStateException("first");
                })
                .addFinalizer(() -> finalized.add("second"))
                .addFinalizer(() -> {
                    throw new IllegalStateException("third");
                });

        var failure = assertThrows(IllegalStateException.class, b::execute);

        assertEquals("first", failure.getMessage());
        assertEquals("third", failure.getSuppressed()[0].getMessage());
        assertEquals(List.of("second"), finalized);
        assertEquals(1, subledger.requests.size());
        assertFalse(b.hasUpdates());
    }

    @Test
    void anAddThatFailsLeavesTheBuilderAsItWas() {
        b.add(Section.ACCOUNTING_HOLDS, "b1", hold("h1"), UpdateStrategy.CREATE_OR_REPLACE);

        assertThrows(IllegalArgumentException.class,
                () -> b.addAll(Section.REGISTRY_ASSETS, java.util.Arrays.asList(USD, null)));
        assertThrows(IllegalArgumentException.class, () -> b.addRaw(Section.ACCOUNTING_HOLDS, "b1",
                List.of(hold("h9"), hold("h1")), UpdateStrategy.CREATE_ONLY, DuplicateStrategy.MERGE));

        assertEquals(1, b.count());
        assertFalse(b.toBulkUpsert().json().has("registry"));
    }

    @Test
    void aRowCanBeAddedAgainWithTheStrategyItAlreadyHas() {
        b.add(Section.ACCOUNTING_HOLDS, "b1", hold("h1"));
        b.add(Section.ACCOUNTING_HOLDS, "b1", hold("h1"), UpdateStrategy.CREATE_OR_IGNORE);

        assertEquals(1, b.count());
        assertEquals(1, b.toBulkUpsert().json().at("/accounting/holds").size());
    }

    @Test
    void executeSkipsAndClearsFinalizersWhenTheUpsertFails() {
        subledger.answer = request -> status(404, "{\"error\":\"KA240202: parent not found\"}");
        var finalized = new ArrayList<String>();
        b.addAll(Section.REGISTRY_ASSETS, List.of(USD)).addFinalizer(() -> finalized.add("done"));

        var failure = assertThrows(BulkUpsertFailedException.class, b::execute);
        assertEquals(SubledgerErrors.PARENT_NOT_FOUND, SubledgerErrors.code(failure).orElseThrow());
        assertEquals(404, failure.status());
        assertEquals("USD", failure.upsert().json().at("/registry/assets/items/0/name").asText());
        assertFalse(b.hasUpdates());

        subledger.answer = request -> ok("{}");
        b.addAll(Section.REGISTRY_ASSETS, List.of(USD));
        b.execute();
        assertEquals(List.of(), finalized);
    }

    @Test
    void autoFlushSendsEachTimeTheThresholdIsReachedAndKeepsConfiguration() {
        var auto = b.autoFlush(2).configure(Section.REGISTRY_ASSETS, SectionSettings.of(UpdateStrategy.CREATE_ONLY));

        auto.add(Section.REGISTRY_ASSETS, new AssetInput().name("A"));
        assertEquals(0, subledger.requests.size());
        auto.add(Section.REGISTRY_ASSETS, new AssetInput().name("B")).add(Section.REGISTRY_ASSETS, new AssetInput().name("C"));
        assertEquals(1, subledger.requests.size());
        assertEquals(2, auto.flushedCount());
        assertEquals(3, auto.totalCount());

        assertTrue(auto.execute().isPresent());
        assertEquals("PUT /api/v1/bulk {\"registry\":{\"assets\":{\"items\":[{\"name\":\"C\"}],"
                + "\"updateStrategy\":\"create_only\"}}}", subledger.sent().get(1));
        assertEquals(3, auto.flushedCount());
        assertThrows(IllegalArgumentException.class, () -> b.autoFlush(0));
    }
}
