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

import io.kaleido.sdk.core.config.ServiceBindingAuth;
import io.kaleido.sdk.core.http.ServiceClientException;
import io.kaleido.sdk.core.http.ServiceClientOptions;
import io.kaleido.sdk.subledger.model.Account;
import io.kaleido.sdk.subledger.model.AccountInput;
import io.kaleido.sdk.subledger.model.BookInput;
import io.kaleido.sdk.subledger.model.JournalEntryInput;
import io.kaleido.sdk.subledger.model.Position;
import io.kaleido.sdk.subledger.model.Posting;
import io.kaleido.sdk.subledger.model.PostingInput;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static io.kaleido.sdk.subledger.FakeSubledger.ok;
import static io.kaleido.sdk.subledger.FakeSubledger.status;
import static org.junit.jupiter.api.Assertions.*;

class SubledgerClientTest {

    private final FakeSubledger subledger = new FakeSubledger();

    // ── Paths ───────────────────────────────────────────────────────────────

    @Test
    void theApiPrefixIsAddedUnlessTheUrlHasIt() {
        var auth = ServiceBindingAuth.basic("u", "p");
        assertEquals("/api/v1", SubledgerClient.apiPrefix(new ServiceClientOptions.WsProxy(subledger, "T", "id", null)));
        assertEquals("/api/v1", SubledgerClient.apiPrefix(
                new ServiceClientOptions.Http("https://host/endpoint/e1/s1/rest", auth, null, null)));
        assertEquals("", SubledgerClient.apiPrefix(
                new ServiceClientOptions.Http("http://subledger.svc:5505/api/v1", auth, null, null)));
    }

    @Test
    void refsAreEncodedInPaths() {
        assertEquals("deposits%3Aalice", SubledgerClient.segment("deposits:alice"));
        assertEquals("urn%3Akld%3Abook%3Dprimary", SubledgerClient.segment("urn:kld:book=primary"));
        assertEquals("a%20b%2Fc", SubledgerClient.segment("a b/c"));
    }

    @Test
    void urnsAreBuiltInCanonicalForm() {
        assertEquals("urn:kld:book=primary", SubledgerClient.bookUrn("primary"));
        assertEquals("urn:kld:book=primary:account=deposits:account=alice",
                SubledgerClient.accountUrn("primary", "deposits", "alice"));
        assertEquals("urn:kld:asset=USD", SubledgerClient.assetUrn("USD"));
    }

    @Test
    void aClientFromConfigGoesStraightToTheBindingUrl(@TempDir Path dir) throws IOException {
        var file = Files.writeString(dir.resolve("config.yaml"), """
                service-bindings:
                  subledger:
                    url: http://127.0.0.1:1/rest
                    auth: {type: basic, username: u, password: p}
                """);

        assertNotNull(SubledgerClient.fromConfig(SubledgerClient.DEFAULT_BINDING, file));
        assertThrows(IllegalArgumentException.class, () -> SubledgerClient.fromConfig("missing", file));
    }

    // ── Books and accounts ──────────────────────────────────────────────────

    @Test
    void anExistingBookIsReturnedAndAMissingOneCreated() {
        subledger.answer = request -> request.method().equals("GET")
                ? status(404, "{\"error\":\"not found\"}")
                : ok("{\"id\":1,\"urn\":\"urn:kld:book=erc20\",\"name\":\"erc20\"}");

        var book = subledger.client().getOrCreateBook(new BookInput().name("erc20"));

        assertEquals("urn:kld:book=erc20", book.getUrn());
        assertEquals(List.of(
                "GET /api/v1/accounting/books/erc20",
                "POST /api/v1/accounting/books {\"name\":\"erc20\"}"), subledger.sent());

        subledger.requests.clear();
        subledger.answer = request -> ok("{\"id\":1,\"urn\":\"urn:kld:book=erc20\",\"name\":\"erc20\"}");
        subledger.client().getOrCreateBook(new BookInput().name("erc20"));
        assertEquals(List.of("GET /api/v1/accounting/books/erc20"), subledger.sent());
    }

    @Test
    void anAccountCreateThatLosesARaceReturnsTheWinner() {
        var gets = new int[1];
        subledger.answer = request -> {
            if (request.method().equals("POST")) {
                return status(409, "{\"error\":\"KA240201 exists\"}");
            }
            return gets[0]++ == 0 ? status(404, "{}")
                    : ok("{\"urn\":\"urn:kld:book=erc20:account=0xabc\",\"name\":\"0xabc\",\"class\":\"liability\","
                    + "\"ownerUrn\":\"urn:kld:party=holders\"}");
        };

        var account = subledger.client().getOrCreateAccount("erc20",
                new AccountInput().name("0xabc").ownerUrn("holders").accountClass(AccountInput.AccountClassEnum.LIABILITY)
                        .labels(Map.of("chain", "evm")));

        assertEquals(Account.AccountClassEnum.LIABILITY, account.getAccountClass());
        assertEquals(List.of(
                "GET /api/v1/accounting/books/erc20/accounts/0xabc",
                "POST /api/v1/accounting/books/erc20/accounts {\"class\":\"liability\",\"labels\":{\"chain\":\"evm\"},"
                        + "\"name\":\"0xabc\",\"ownerUrn\":\"holders\"}",
                "GET /api/v1/accounting/books/erc20/accounts/0xabc"), subledger.sent());
    }

    @Test
    void aNestedAccountIsLookedUpByItsPath() {
        subledger.answer = request -> ok("{\"name\":\"alice\"}");
        var client = subledger.client();

        client.getOrCreateAccount("b", new AccountInput().name("alice").ownerUrn("p")
                .accountClass(AccountInput.AccountClassEnum.ASSET).parentAccountUrn("deposits"));
        client.getOrCreateAccount("b", new AccountInput().name("bob").ownerUrn("p")
                .accountClass(AccountInput.AccountClassEnum.ASSET).parentAccountUrn("urn:kld:book=b:account=deposits"));

        assertEquals(List.of(
                "GET /api/v1/accounting/books/b/accounts/deposits%3Aalice",
                "GET /api/v1/accounting/books/b/accounts/urn%3Akld%3Abook%3Db%3Aaccount%3Ddeposits%3Aaccount%3Dbob"),
                subledger.sent());
    }

    @Test
    void otherErrorsAreNotTakenForAMissingRow() {
        subledger.answer = request -> status(503, "unavailable");

        var e = assertThrows(ServiceClientException.class, () -> subledger.client().getBook("erc20"));
        assertEquals(503, e.status());
        assertTrue(e.retryable());
    }

    // ── Journal entries and positions ───────────────────────────────────────

    private static final JournalEntryInput ENTRY = new JournalEntryInput().name("0xt-1").type("transfer")
            .correlationId("0xt")
            .postings(List.of(posting("0xa", PostingInput.DirectionEnum.DEBIT), posting("0xb", PostingInput.DirectionEnum.CREDIT)));

    private static PostingInput posting(String account, PostingInput.DirectionEnum direction) {
        return new PostingInput().accountUrn(account).assetUrn("TKN").direction(direction).amount("5")
                .effectiveTime("2026-01-01T00:00:00Z");
    }

    @Test
    void anEntryIsPostedWithItsPostings() {
        subledger.answer = request -> ok("""
                {"urn":"urn:kld:book=erc20:journalentry=0xt-1","name":"0xt-1","type":"transfer","postings":[
                  {"accountUrn":"urn:kld:book=erc20:account=0xa","direction":"debit","amount":"5","signedAmount":"-5"},
                  {"accountUrn":"urn:kld:book=erc20:account=0xb","direction":"credit","amount":"5","signedAmount":"5"}]}
                """);

        var posted = subledger.client().postJournalEntryIfAbsent("erc20", ENTRY);

        assertTrue(posted.created());
        assertEquals(Posting.DirectionEnum.DEBIT, posted.entry().getPostings().getFirst().getDirection());
        assertEquals("-5", posted.entry().getPostings().getFirst().getSignedAmount());
        assertEquals(List.of("POST /api/v1/accounting/books/erc20/journal-entries {\"correlationId\":\"0xt\","
                + "\"name\":\"0xt-1\",\"postings\":["
                + "{\"accountUrn\":\"0xa\",\"amount\":\"5\",\"assetUrn\":\"TKN\",\"direction\":\"debit\",\"effectiveTime\":\"2026-01-01T00:00:00Z\"},"
                + "{\"accountUrn\":\"0xb\",\"amount\":\"5\",\"assetUrn\":\"TKN\",\"direction\":\"credit\",\"effectiveTime\":\"2026-01-01T00:00:00Z\"}],"
                + "\"type\":\"transfer\"}"), subledger.sent());
    }

    @Test
    void aReplayedEntryReturnsTheStoredOne() {
        subledger.answer = request -> request.method().equals("POST")
                ? status(409, "{\"error\":\"KA240201 exists\"}")
                : ok("{\"name\":\"0xt-1\",\"type\":\"transfer\"}");

        var posted = subledger.client().postJournalEntryIfAbsent("erc20", ENTRY);

        assertFalse(posted.created());
        assertEquals("0xt-1", posted.entry().getName());
        assertEquals("GET /api/v1/accounting/books/erc20/journal-entries/0xt-1?includeChildren=true",
                subledger.sent().getLast());
    }

    @Test
    void aRejectedEntryIsAnError() {
        subledger.answer = request -> status(400, "{\"error\":\"KA270203 postings do not net to zero\"}");

        var e = assertThrows(ServiceClientException.class,
                () -> subledger.client().postJournalEntryIfAbsent("erc20", ENTRY));
        assertEquals(400, e.status());
        assertFalse(e.retryable());
        assertEquals(1, subledger.requests.size());
    }

    @Test
    void aPositionIsFoundByAccountAndAsset() {
        subledger.answer = request -> ok("""
                {"count":1,"items":[{"accountUrn":"urn:kld:book=erc20:account=0xb","assetUrn":"urn:kld:asset=TKN",
                  "class":"liability","debits":"0","credits":"5","balance":"5","normalBalance":"5"}]}
                """);
        var client = subledger.client();

        var position = client.getPosition("erc20", SubledgerClient.accountUrn("erc20", "0xb"),
                SubledgerClient.assetUrn("TKN"));

        assertEquals("5", position.orElseThrow().getNormalBalance());
        assertEquals(Position.AccountClassEnum.LIABILITY, position.get().getAccountClass());
        assertEquals("GET /api/v1/accounting/books/erc20/positions?accountUrn=urn%3Akld%3Abook%3Derc20%3Aaccount%3D0xb"
                + "&assetUrn=urn%3Akld%3Aasset%3DTKN&limit=1", subledger.sent().getFirst());

        subledger.answer = request -> ok("{\"count\":0,\"items\":[]}");
        assertTrue(client.getPosition("erc20", "x", "y").isEmpty());
    }

    @Test
    void aBookNotYetMadeHasNoPositions() {
        subledger.answer = request -> status(404, "{\"error\":\"KA240283: book 'erc20' not found\"}");

        assertTrue(subledger.client().getPosition("erc20", "x", "y").isEmpty());

        subledger.answer = request -> status(500, "{}");
        assertThrows(ServiceClientException.class, () -> subledger.client().getPosition("erc20", "x", "y"));
    }
}
