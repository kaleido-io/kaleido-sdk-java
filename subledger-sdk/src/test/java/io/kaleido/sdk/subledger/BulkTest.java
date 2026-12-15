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

import com.fasterxml.jackson.databind.JsonNode;
import io.kaleido.sdk.core.http.ServiceClientException;
import io.kaleido.sdk.subledger.model.AssetInput;
import io.kaleido.sdk.subledger.model.HoldInput;
import io.kaleido.sdk.subledger.model.JournalEntry;
import io.kaleido.sdk.subledger.model.JournalEntryInput;
import io.kaleido.sdk.subledger.model.PartyInput;
import io.kaleido.sdk.subledger.model.PostingInput;
import io.kaleido.sdk.subledger.model.Transaction;
import io.kaleido.sdk.subledger.model.TransactionInput;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static io.kaleido.sdk.subledger.FakeSubledger.ok;
import static io.kaleido.sdk.subledger.FakeSubledger.status;
import static org.junit.jupiter.api.Assertions.*;

class BulkTest {

    private final FakeSubledger subledger = new FakeSubledger();

    @Test
    void statusIsRead() {
        subledger.answer = request -> ok("{\"ready\":true}");

        assertTrue(subledger.client().getStatus().ready());
        assertEquals(List.of("GET /api/v1/status"), subledger.sent());
    }

    @Test
    void aBulkUpsertIsPutWithAnEntryPerRoot() {
        subledger.answer = request -> ok("""
                {"registry": {"assets": {"created": ["urn:kld:asset=USD"], "updated": [], "ignored": []}},
                 "lifecycle": {
                   "transactions": [{
                     "transactionTypeUrn": "urn:kld:transactiontype=td-transfer",
                     "rows": [{"urn": "urn:kld:transactiontype=td-transfer:transaction=tx1", "name": "tx1"}]}],
                   "signals": {"inserted": ["k1"], "ignored": ["k2"]}}}""");
        var settings = SectionSettings.of(UpdateStrategy.CREATE_ONLY, LabelStrategy.CREATE_OR_IGNORE);
        var upsert = new BulkUpsert()
                .add(Section.REGISTRY_ASSETS, settings.withOptions(ReturnOptions.STATUS), List.of(new AssetInput().name("USD")))
                .add(Section.LIFECYCLE_TRANSACTIONS, "td-transfer", settings.withOptions(ReturnOptions.ROWS),
                        List.of(new TransactionInput().name("tx1")));

        var result = subledger.client().bulkUpsert(upsert);

        assertEquals(2, upsert.size());
        assertEquals(List.of("PUT /api/v1/bulk {"
                + "\"lifecycle\":{\"transactions\":[{\"items\":[{\"name\":\"tx1\"}],"
                + "\"labelStrategy\":\"create_or_ignore\",\"options\":{\"returnRows\":true},"
                + "\"transactionTypeUrn\":\"td-transfer\",\"updateStrategy\":\"create_only\"}]},"
                + "\"registry\":{\"assets\":{\"items\":[{\"name\":\"USD\"}],"
                + "\"labelStrategy\":\"create_or_ignore\",\"options\":{\"returnStatus\":true},"
                + "\"updateStrategy\":\"create_only\"}}}"), subledger.sent());

        var assets = result.entries(Section.REGISTRY_ASSETS).get(0);
        assertNull(assets.root());
        assertEquals(List.of("urn:kld:asset=USD"), assets.created());
        assertEquals(List.of(), assets.rows());

        var transactions = result.entries(Section.LIFECYCLE_TRANSACTIONS).get(0);
        assertEquals("urn:kld:transactiontype=td-transfer", transactions.root());
        assertEquals("tx1", transactions.rows().get(0).getName());
        Transaction row = result.rows(Section.LIFECYCLE_TRANSACTIONS).get(0);
        assertEquals("urn:kld:transactiontype=td-transfer:transaction=tx1", row.getUrn());
        assertEquals("tx1", result.rows(Section.LIFECYCLE_TRANSACTIONS, JsonNode.class).get(0).get("name").asText());
        assertEquals("tx1", result.entries(Section.LIFECYCLE_TRANSACTIONS, Map.class).get(0).rows().get(0).get("name"));

        var signals = result.entries(Section.LIFECYCLE_SIGNALS).get(0);
        assertEquals(List.of("k1"), signals.created());
        assertEquals(List.of("k2"), signals.ignored());

        assertEquals(List.of(), result.entries(Section.TOKEN_TRANSFERS));
        assertEquals(List.of(), result.rows(Section.TOKEN_TRANSFERS, JsonNode.class));
    }

    @Test
    void modelTypesAreItemsAndOnlyTheirSetFieldsAreSent() {
        var entry = new JournalEntryInput().name("wire-42").type("deposit").postings(List.of(
                new PostingInput().accountUrn("cash").assetUrn("USD").direction(PostingInput.DirectionEnum.DEBIT).amount("10000"),
                new PostingInput().accountUrn("alice").assetUrn("USD").direction(PostingInput.DirectionEnum.CREDIT).amount("10000")));

        var body = new BulkUpsert().add(Section.ACCOUNTING_JOURNAL_ENTRIES, "primary",
                SectionSettings.of(UpdateStrategy.CREATE_OR_IGNORE), List.of(entry)).json();

        var item = body.at("/accounting/journalEntries/0/items/0");
        assertEquals("primary", body.at("/accounting/journalEntries/0/bookUrn").asText());
        assertEquals("wire-42", item.get("name").asText());
        assertEquals(2, item.get("postings").size());
        assertEquals("debit", item.at("/postings/0/direction").asText());
        assertFalse(item.has("labels"));
    }

    @Test
    void aBulkUpsertBodyIsChecked() {
        var settings = SectionSettings.of(UpdateStrategy.CREATE_ONLY);
        var upsert = new BulkUpsert().add(Section.REGISTRY_ASSETS, settings, List.of(new AssetInput().name("USD")));

        assertThrows(IllegalArgumentException.class,
                () -> upsert.add(Section.REGISTRY_ASSETS, settings, List.of(new AssetInput().name("EUR"))));
        assertThrows(IllegalArgumentException.class,
                () -> upsert.addRaw(Section.ACCOUNTING_HOLDS, null, settings, List.of(new HoldInput().name("h"))));
        assertThrows(IllegalArgumentException.class,
                () -> upsert.add(Section.REGISTRY_PARTIES, SectionSettings.NONE, List.of(new PartyInput().name("p"))));
        assertThrows(IllegalArgumentException.class,
                () -> upsert.add(Section.TOKEN_BALANCES, "usdc", settings, List.of()));
        assertEquals(1, upsert.size());
    }

    @Test
    void aBulkQueryIsPostedAndItsPagesRead() {
        subledger.answer = request -> ok("""
                {"accounting": {
                   "books": {"count": 1, "allItems": true, "items": [{"name": "primary"}]},
                   "journalEntries": [
                     {"bookUrn": "urn:kld:book=primary", "count": 1, "allItems": false,
                      "items": [{"name": "wire-42", "type": "deposit", "postings": [{"amount": "10000"}]}]},
                     {"bookUrn": "urn:kld:book=other", "count": 0, "allItems": true, "items": []}]}}""");
        var query = new BulkQuery()
                .query(Section.ACCOUNTING_BOOKS, Query.create().limit(10))
                .query(Section.ACCOUNTING_JOURNAL_ENTRIES, "primary",
                        Query.create().eq("label.uetr", "demo-uetr-tx1").sort("-created").limit(1))
                .query(Section.ACCOUNTING_JOURNAL_ENTRIES, "other", Query.create())
                .includeChildren(true);

        var result = subledger.client().bulkQuery(query);

        assertEquals(List.of("POST /api/v1/bulk/query {\"accounting\":{\"books\":{\"limit\":10},"
                + "\"journalEntries\":[{\"bookUrn\":\"primary\","
                + "\"equal\":[{\"field\":\"label.uetr\",\"value\":\"demo-uetr-tx1\"}],\"limit\":1,"
                + "\"sort\":[\"-created\"]},{\"bookUrn\":\"other\"}]},"
                + "\"options\":{\"includeChildren\":true}}"), subledger.sent());

        var books = result.pages(Section.ACCOUNTING_BOOKS).get(0);
        assertNull(books.root());
        assertEquals("primary", books.items().get(0).getName());
        assertEquals(1L, books.count());
        assertTrue(books.allItems());

        var pages = result.pages(Section.ACCOUNTING_JOURNAL_ENTRIES);
        assertEquals(List.of("urn:kld:book=primary", "urn:kld:book=other"),
                pages.stream().map(page -> page.root()).toList());
        assertFalse(pages.get(0).allItems());

        List<JournalEntry> entries = result.items(Section.ACCOUNTING_JOURNAL_ENTRIES);
        assertEquals(1, entries.size());
        assertEquals("wire-42", entries.get(0).getName());
        assertEquals("10000", entries.get(0).getPostings().get(0).getAmount());

        assertEquals(List.of(), result.pages(Section.TOKEN_BALANCES));
        assertEquals(List.of(), result.items(Section.TOKEN_BALANCES));
    }

    @Test
    void aBulkQueryBodyIsChecked() {
        var query = new BulkQuery().query(Section.REGISTRY_ASSETS, Query.create());

        assertThrows(IllegalArgumentException.class, () -> query.query(Section.REGISTRY_ASSETS, Query.create()));
    }

    @Test
    void aQueryIsWrittenAsFilterJson() {
        var query = Query.create()
                .eq("name", "tx1").neq("type", "x").contains("a", "b").startsWith("c", "d").endsWith("e", "f")
                .lt("n", 1).lte("n", 2).gt("n", 3).gte("n", 4)
                .in("state", "open", "held").notIn("state", "closed")
                .isNull("outcome").isNotNull("created")
                .where("equal", "owner", "ALICE", true, true)
                .or(Query.create().eq("x", true).limit(5), Query.create().eq("y", 2))
                .and(Query.create().gt("z", 1))
                .sort("-created", "name").skip(20).limit(10).fields("name", "urn");

        assertEquals("{\"and\":[{\"greaterThan\":[{\"field\":\"z\",\"value\":1}]}],"
                + "\"contains\":[{\"field\":\"a\",\"value\":\"b\"}],"
                + "\"endsWith\":[{\"field\":\"e\",\"value\":\"f\"}],"
                + "\"equal\":[{\"field\":\"name\",\"value\":\"tx1\"},"
                + "{\"caseInsensitive\":true,\"field\":\"owner\",\"not\":true,\"value\":\"ALICE\"}],"
                + "\"fields\":[\"name\",\"urn\"],"
                + "\"greaterThan\":[{\"field\":\"n\",\"value\":3}],"
                + "\"greaterThanOrEqual\":[{\"field\":\"n\",\"value\":4}],"
                + "\"in\":[{\"field\":\"state\",\"values\":[\"open\",\"held\"]}],"
                + "\"lessThan\":[{\"field\":\"n\",\"value\":1}],\"lessThanOrEqual\":[{\"field\":\"n\",\"value\":2}],"
                + "\"limit\":10,\"neq\":[{\"field\":\"type\",\"value\":\"x\"}],"
                + "\"nin\":[{\"field\":\"state\",\"values\":[\"closed\"]}],"
                + "\"null\":[{\"field\":\"outcome\"},{\"field\":\"created\",\"not\":true}],"
                + "\"or\":[{\"equal\":[{\"field\":\"x\",\"value\":true}]},{\"equal\":[{\"field\":\"y\",\"value\":2}]}],"
                + "\"skip\":20,\"sort\":[\"-created\",\"name\"],"
                + "\"startsWith\":[{\"field\":\"c\",\"value\":\"d\"}]}",
                FakeSubledger.sorted(query.json()).toString());
    }

    @Test
    void aQueryTakesACollectionOfValuesAndCanCombineItself() {
        var query = Query.create().in("state", List.of("open", "held")).notIn("type", List.of("x"));
        assertEquals("{\"in\":[{\"field\":\"state\",\"values\":[\"open\",\"held\"]}],"
                + "\"nin\":[{\"field\":\"type\",\"values\":[\"x\"]}]}", query.json().toString());

        assertThrows(IllegalArgumentException.class, () -> Query.create().where("limit", "a", 1, false, false));

        var self = Query.create().eq("a", 1);
        self.or(self).and();
        assertEquals("{\"equal\":[{\"field\":\"a\",\"value\":1}],"
                + "\"or\":[{\"equal\":[{\"field\":\"a\",\"value\":1}]}]}", self.json().toString());
    }

    @Test
    void everySectionHasItsOwnPathAndScopedSectionsHaveARootField() {
        var paths = new HashSet<String>();
        for (var section : Section.values()) {
            assertTrue(paths.add(section.path()), section.path());
            if (section.scoped()) {
                assertNotNull(section.module().rootField(), section.path());
            }
        }
        assertEquals(38, Section.values().stream().filter(Section::writable).count());
        assertEquals(43, Section.values().size());
    }

    @Test
    void theErrorCodeIsReadFromTheBodyThenTheMessage() {
        subledger.answer = request -> status(400, "{\"error\":\"KA240225: URN named twice\"}");
        var failure = assertThrows(ServiceClientException.class, () -> subledger.client().bulkUpsert(new BulkUpsert()));

        assertEquals(SubledgerErrors.DUPLICATE_URN, SubledgerErrors.code(failure).orElseThrow());
        assertEquals(SubledgerErrors.PARENT_NOT_FOUND, SubledgerErrors.code(new ServiceClientException("failed", 404,
                "{\"detail\":\"KA240225 seen\",\"error\":\"KA240202: no parent\"}", null)).orElseThrow());
        assertEquals("KA240201", SubledgerErrors.code(new IllegalStateException("KA240201 exists")).orElseThrow());
        assertTrue(SubledgerErrors.code(new IllegalStateException("boom")).isEmpty());
        assertTrue(SubledgerErrors.code(new IllegalStateException("XKA240201")).isEmpty());
    }

    @Test
    void aFieldThatWasNotSetIsLeftOut() {
        // The OpenAPI document calls effectiveTime required; it is still left out when not set.
        var posting = new PostingInput().accountUrn("cash").amount("1");
        assertEquals("{\"accountUrn\":\"cash\",\"amount\":\"1\"}", Models.tree(posting).toString());
    }
}
