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

import com.fasterxml.jackson.core.type.TypeReference;
import io.kaleido.sdk.core.http.ServiceClient;
import io.kaleido.sdk.core.http.ServiceClientException;
import io.kaleido.sdk.core.http.ServiceClientOptions;
import io.kaleido.sdk.subledger.model.Account;
import io.kaleido.sdk.subledger.model.AccountInput;
import io.kaleido.sdk.subledger.model.Book;
import io.kaleido.sdk.subledger.model.BookInput;
import io.kaleido.sdk.subledger.model.BulkQueryResult;
import io.kaleido.sdk.subledger.model.BulkUpsertResult;
import io.kaleido.sdk.subledger.model.ItemsResult;
import io.kaleido.sdk.subledger.model.JournalEntry;
import io.kaleido.sdk.subledger.model.JournalEntryInput;
import io.kaleido.sdk.subledger.model.Position;
import io.kaleido.sdk.subledger.model.Status;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Typed client for the Subledger: bulk upsert and bulk query across every collection, and the
 * accounting API's books, accounts, journal entries and positions.
 *
 * <pre>{@code
 * // Inside a workflow engine provider, as the user behind the request:
 * var subledger = new SubledgerClient(context.serviceClientOptions("subledger", authRef));
 *
 * // Outside one, from the subledger binding in KALEIDO_CONFIG_FILE:
 * var subledger = SubledgerClient.fromConfig();
 * }</pre>
 *
 * <p>Refs in paths (a book, an account, an entry) take a canonical URN or a name path, such as
 * {@code deposits:alice} for a nested account. A lookup returns empty for a 404; any other status
 * outside 2xx throws {@link ServiceClientException}.
 */
public class SubledgerClient extends ServiceClient implements SubledgerReader, SubledgerWriter {

    /** The binding name {@link #fromConfig()} resolves. */
    public static final String DEFAULT_BINDING = "subledger";

    private static final TypeReference<ItemsResult<Book>> BOOKS_PAGE = new TypeReference<>() {};
    private static final TypeReference<ItemsResult<Account>> ACCOUNTS_PAGE = new TypeReference<>() {};
    private static final TypeReference<ItemsResult<JournalEntry>> ENTRIES_PAGE = new TypeReference<>() {};
    private static final TypeReference<ItemsResult<Position>> POSITIONS_PAGE = new TypeReference<>() {};

    private final String apiPrefix;

    public SubledgerClient(ServiceClientOptions options) {
        super(options);
        this.apiPrefix = apiPrefix(options);
    }

    /** A client for the {@code subledger} binding in the file named by {@code KALEIDO_CONFIG_FILE}. */
    public static SubledgerClient fromConfig() {
        return fromConfig(DEFAULT_BINDING);
    }

    /** A client for a non-hosted binding in the file named by {@code KALEIDO_CONFIG_FILE}. */
    public static SubledgerClient fromConfig(String binding) {
        return new SubledgerClient(ServiceClientOptions.fromConfig(binding));
    }

    /** A client for a non-hosted binding in a config file. */
    public static SubledgerClient fromConfig(String binding, Path file) {
        return new SubledgerClient(ServiceClientOptions.fromConfig(binding, file));
    }

    /**
     * The {@code /api/v1} prefix to add to paths. A hosted binding, like an external one, points at
     * the service's {@code /rest} endpoint; only a URL that already includes it needs none.
     */
    static String apiPrefix(ServiceClientOptions options) {
        return switch (options) {
            case ServiceClientOptions.WsProxy proxy -> "/api/v1";
            case ServiceClientOptions.Http http -> http.url() != null && http.url().contains("/api/v1") ? "" : "/api/v1";
        };
    }

    /** Encodes a ref for a path. */
    static String segment(String ref) {
        return URLEncoder.encode(ref, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private String books() {
        return apiPrefix + "/accounting/books";
    }

    private String book(String bookRef) {
        return books() + "/" + segment(bookRef);
    }

    // ── URNs ──

    /** The canonical URN of a book. */
    public static String bookUrn(String book) {
        return "urn:kld:book=" + book;
    }

    /** The canonical URN of an account, nested accounts outermost first. */
    public static String accountUrn(String book, String... accounts) {
        var urn = new StringBuilder(bookUrn(book));
        for (var account : accounts) {
            urn.append(":account=").append(account);
        }
        return urn.toString();
    }

    /** The canonical URN of a registry asset. */
    public static String assetUrn(String asset) {
        return "urn:kld:asset=" + asset;
    }

    // ── Status ──

    public Status getStatus() {
        return get(apiPrefix + "/status", Status.class);
    }

    // ── Bulk ──

    /**
     * Writes any mix of collections in one request. Each row may be named only once;
     * {@link #newBulkUpsertBuilder} combines repeats for you.
     */
    @Override
    public BulkUpsertResult bulkUpsert(BulkUpsert upsert) {
        return put(apiPrefix + "/bulk", upsert, BulkUpsertResult.class);
    }

    /** Queries any mix of collections in one request. */
    @Override
    public BulkQueryResult bulkQuery(BulkQuery query) {
        return post(apiPrefix + "/bulk/query", query, BulkQueryResult.class);
    }

    /**
     * A new, empty {@link BulkUpsertBuilder} that sends through this client.
     *
     * @param defaults the settings of every section the builder is not configured otherwise for;
     *                 needs an {@code updateStrategy}
     */
    public BulkUpsertBuilder newBulkUpsertBuilder(SectionSettings defaults) {
        return new BulkUpsertBuilder(this, defaults);
    }

    // ── Books ──

    public ItemsResult<Book> getBooks(Map<String, ?> params) {
        return get(books(), params, BOOKS_PAGE);
    }

    public Optional<Book> getBook(String bookRef) {
        return find(book(bookRef), Map.of(), Book.class);
    }

    /** Creates a book; a 409 when it exists. */
    public Book createBook(BookInput book) {
        return post(books(), Models.tree(book), Book.class);
    }

    /** The book named in {@code book}, created when it does not exist. */
    public Book getOrCreateBook(BookInput book) {
        return getOrCreate(() -> getBook(book.getName()), () -> createBook(book));
    }

    // ── Accounts ──

    public ItemsResult<Account> getAccounts(String bookRef, Map<String, ?> params) {
        return get(book(bookRef) + "/accounts", params, ACCOUNTS_PAGE);
    }

    public Optional<Account> getAccount(String bookRef, String accountRef) {
        return find(book(bookRef) + "/accounts/" + segment(accountRef), Map.of(), Account.class);
    }

    /** Creates an account; a 409 when it exists. */
    public Account createAccount(String bookRef, AccountInput account) {
        return post(book(bookRef) + "/accounts", Models.tree(account), Account.class);
    }

    /**
     * The account named in {@code account}, created when it does not exist. An existing account
     * is returned as it is, even when its owner or class differ.
     */
    public Account getOrCreateAccount(String bookRef, AccountInput account) {
        var parent = account.getParentAccountUrn();
        var ref = parent == null || parent.isEmpty() ? account.getName()
                : parent + (parent.startsWith("urn:") ? ":account=" : ":") + account.getName();
        return getOrCreate(() -> getAccount(bookRef, ref), () -> createAccount(bookRef, account));
    }

    // ── Journal entries ──

    public ItemsResult<JournalEntry> getJournalEntries(String bookRef, Map<String, ?> params) {
        return get(book(bookRef) + "/journal-entries", params, ENTRIES_PAGE);
    }

    /** An entry with its postings. */
    public Optional<JournalEntry> getJournalEntry(String bookRef, String entryRef) {
        return find(book(bookRef) + "/journal-entries/" + segment(entryRef), Map.of("includeChildren", true),
                JournalEntry.class);
    }

    /**
     * Posts an entry, and updates the positions of the accounts it touches. A 409 when an entry
     * of that name is already in the book.
     */
    public JournalEntry postJournalEntry(String bookRef, JournalEntryInput entry) {
        return post(book(bookRef) + "/journal-entries", Models.tree(entry), JournalEntry.class);
    }

    /**
     * Posts an entry unless one of that name is already in the book, so a replay is harmless:
     * positions move only when the entry is new. On a replay the stored entry is returned as it
     * is, without comparing it to {@code entry}.
     *
     * @return the entry, and whether this call created it
     */
    public Posted postJournalEntryIfAbsent(String bookRef, JournalEntryInput entry) {
        try {
            return new Posted(postJournalEntry(bookRef, entry), true);
        } catch (ServiceClientException e) {
            if (e.status() != 409) {
                throw e;
            }
            var existing = getJournalEntry(bookRef, entry.getName()).orElseThrow(() -> e);
            return new Posted(existing, false);
        }
    }

    /** An entry, and whether the call that returned it created it. */
    public record Posted(JournalEntry entry, boolean created) {
    }

    // ── Positions ──

    public ItemsResult<Position> getPositions(String bookRef, Map<String, ?> params) {
        return get(book(bookRef) + "/positions", params, POSITIONS_PAGE);
    }

    /**
     * The position of one asset in one account, empty when nothing was ever posted to it, including
     * when the book does not exist yet. The filters match stored values, so both take canonical URNs
     * ({@link #accountUrn}, {@link #assetUrn}).
     */
    public Optional<Position> getPosition(String bookRef, String accountUrn, String assetUrn) {
        var params = new LinkedHashMap<String, Object>();
        params.put("accountUrn", accountUrn);
        params.put("assetUrn", assetUrn);
        params.put("limit", 1);
        ItemsResult<Position> page;
        try {
            page = getPositions(bookRef, params);
        } catch (ServiceClientException e) {
            if (e.status() == 404) {
                return Optional.empty();
            }
            throw e;
        }
        return page == null || page.items() == null ? Optional.empty() : page.items().stream().findFirst();
    }

    // ──

    /** Finds, else creates; a create that loses a race to another writer finds the winner's row. */
    private static <T> T getOrCreate(Supplier<Optional<T>> find, Supplier<T> create) {
        var found = find.get();
        if (found.isPresent()) {
            return found.get();
        }
        try {
            return create.get();
        } catch (ServiceClientException e) {
            if (e.status() != 409) {
                throw e;
            }
            return find.get().orElseThrow(() -> e);
        }
    }
}
