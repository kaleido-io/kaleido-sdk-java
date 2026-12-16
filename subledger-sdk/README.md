# Kaleido Subledger SDK

A typed client for the Subledger: bulk upsert and bulk query across every collection, and the
accounting API's books, accounts, journal entries and positions. It is built on [`core-sdk`](../core-sdk/README.md)'s `ServiceClient`, so it reaches the
Subledger the same way through a hosted or a non-hosted binding.

### Creating a client

```java
// Inside a workflow engine provider, as the user behind the request:
var subledger = new SubledgerClient(context.serviceClientOptions("subledger", authRef));

// Outside one, from the subledger binding in KALEIDO_CONFIG_FILE:
var subledger = SubledgerClient.fromConfig();
```

### Bulk upsert and bulk query

A bulk body groups collections by module: registry, accounting, blockchain, token, lifecycle
and data.
Each collection is a constant of `Section`, named for its module and itself, such as
`Section.REGISTRY_ASSETS` or `Section.ACCOUNTING_JOURNAL_ENTRIES`, and carries the types it is
written and read as: the methods that take it accept only its items and return its rows. A
collection written under a root (a book, a chain, a token, a transaction type or a store) takes that root
after the section, and one entry per root; the others take a single entry and no root, and the
compiler holds you to it.

```java
var settings = SectionSettings.of(UpdateStrategy.CREATE_ONLY, LabelStrategy.CREATE_OR_IGNORE);

// PUT /api/v1/bulk
BulkUpsertResult written = subledger.bulkUpsert(new BulkUpsert()
        .add(Section.REGISTRY_ASSETS, settings, List.of(new AssetInput().name("USD").decimals(2)))
        .add(Section.LIFECYCLE_TRANSACTIONS, "td-transfer", settings.withOptions(ReturnOptions.ROWS),
                List.of(new TransactionInput().name("tx1").labels(Map.of("uetr", "demo-uetr-tx1")))));
List<Transaction> rows = written.rows(Section.LIFECYCLE_TRANSACTIONS);

// POST /api/v1/bulk/query
BulkQueryResult found = subledger.bulkQuery(new BulkQuery()
        .query(Section.LIFECYCLE_TRANSACTIONS, "td-transfer", Query.create().eq("label.uetr", "demo-uetr-tx1"))
        .query(Section.REGISTRY_ASSETS, Query.create().limit(10))
        .includeChildren(true));
List<Transaction> transactions = found.items(Section.LIFECYCLE_TRANSACTIONS);
List<Asset> assets = found.items(Section.REGISTRY_ASSETS);
```

`SectionSettings` are the settings the service takes with each entry: `updateStrategy`, what
to do with a row that already exists, is required; `labelStrategy` is required when the items
carry labels; and the entry reports back only what its `ReturnOptions` ask for.

To read rows as a type of your own, a `Map` or a `JsonNode` instead, pass it:
`found.items(Section.REGISTRY_ASSETS, JsonNode.class)`. `Section.values()` lists every
collection, for code that chooses one at run time.

A query result has a page (`count`, `allItems`, `items`) per query: `pages(section)` returns
them in the order asked, each with the root it read, and `items(section)` returns the items of
all of them. Positions, postings, token balances and balance changes, and lifecycle events can
be queried but not written.

### Model types

The types in `io.kaleido.sdk.subledger.model` that mirror the service's schemas (`AssetInput`,
`Transaction`, `JournalEntry`, …) are generated from its OpenAPI document,
[`swagger/subledger.yaml`](./swagger/subledger.yaml), by
[OpenAPI Generator](https://openapi-generator.tech) when the module is built; they are not in
`src`. Each field has a fluent setter of its name beside the usual `get` and `set`, and fields
left unset are not sent. An IDE shows them once the module has been built or
`./gradlew :subledger-sdk:openApiGenerate` has run.

```java
var leg = new LegInput().transactionUrn("tx1").name("main").assetUrn("USD").amount("100");
String asset = leg.getAssetUrn();
```

Amounts and other big integers are strings, as on the wire, and so are times. A field with a
fixed set of values is an enum inside its type, such as `PostingInput.DirectionEnum`; a value
the service adds later reads as `UNKNOWN_DEFAULT_OPEN_API` instead of failing. To take a new
version of the API, replace the swagger file and build: `SectionSwaggerTest` fails if `Section`
no longer matches the document. A new collection is one constant in `Section`.

### BulkUpsertBuilder

A bulk body may name each row only once. The builder collects writes as you find them and
combines repeats of a row before sending.

```java
var batch = subledger.newBulkUpsertBuilder(
        SectionSettings.of(UpdateStrategy.CREATE_ONLY, LabelStrategy.CREATE_OR_IGNORE));
batch.configure(Section.LIFECYCLE_TRANSACTIONS, SectionSettings.NONE.withOptions(ReturnOptions.ROWS));

batch.add(Section.LIFECYCLE_TRANSACTIONS, "td-transfer", new TransactionInput().name("tx1"));
batch.add(Section.LIFECYCLE_LEGS, "td-transfer", new LegInput().transactionUrn("tx1").name("main")
        .assetUrn("USD").amount("100").fromUrn("alice").toUrn("bob"));

Optional<BulkUpsertResult> result = batch.execute();
```

| Method | Description |
| --- | --- |
| `add(section, item, [duplicates])` | Adds an item to a collection that is not under a root, such as `add(Section.REGISTRY_ASSETS, asset)` |
| `add(section, root, item, [updateStrategy], [duplicates])` | Adds an item to a collection under a root, such as `add(Section.ACCOUNTING_HOLDS, "primary", hold, UpdateStrategy.CREATE_ONLY)` |
| `addAll(section, [root,] items)` | The same for several items |
| `configure(section, settings)` | Overrides the default settings for a section, field by field |
| `addFinalizer(fn)` | Runs `fn` after the next successful `execute()` |
| `toBulkUpsert()` | The body for the items held |
| `addRaw(section, root, items, updateStrategy, duplicates)` | Adds items as a `Map`, a `JsonNode` or a type of your own, to send a field the model type does not have yet |
| `clearConfiguration([section])` | Forgets what `configure` set; a setting otherwise keeps the first value it is given |
| `execute()` | Sends the body and returns its result, empty when there was nothing to send. Items and finalizers are cleared whether it succeeds or throws; settings are kept |
| `autoFlush(n)` | A wrapper that executes each time `n` rows are held, so no request carries more; call its `execute()` at the end for the rest, and `onFlush(fn)` to receive each flush's result |
| `hasUpdates()`, `count()` | What the builder holds |

An item of a collection under a root can be added with its own `updateStrategy`, in place of
the collection's. It is sent in the same request, in an entry of its own, and the items added
without one are not affected. A row has one strategy: adding it again with another throws
`IllegalArgumentException`. A collection that is not under a root (`registry.*`,
`accounting.books`, `blockchain.chains`, `token.tokens`, `lifecycle.transactionTypes`,
`lifecycle.signals` and `data.stores`) has a single entry in a request and so one strategy, set with `configure`;
its add methods take none.

Items for the same row are combined by `DuplicateStrategy`: `MERGE` (the default) deep-merges,
`SKIP` keeps the first and `REPLACE` keeps the last. A merge joins objects such as labels field
by field and replaces any other value, a list included: adding a journal entry twice leaves it
with its postings once. An item needs the field that names its row, such as `name`. A row is identified by its section, its
root and the section's identity fields (`Section.identity()`). Refs are compared as written: a
name and a full URN for the same parent are not combined, and the service rejects the request
with `KA240225` when both resolve to the same URN. The root is the one the add is given; a root
field set on the item itself, such as `bookUrn`, is not looked at.

When the upsert fails, `execute()` throws `BulkUpsertFailedException`, a
`ServiceClientException` that holds the upsert the builder no longer does, so it can be sent
again with `subledger.bulkUpsert(e.upsert())`. With auto-flush, the add that caused the flush
throws it; rows sent by earlier flushes stay written. A row is merged only while it is held: an
item for a row an earlier flush already sent goes out again as an item of its own.

### Errors

A failed request throws `ServiceClientException`. `SubledgerErrors.code(e)` reads its
`KAxxxxxx` code, and `SubledgerErrors` names the common ones:

```java
try {
    batch.execute();
} catch (ServiceClientException e) {
    if (SubledgerErrors.code(e).filter(SubledgerErrors.PARENT_NOT_FOUND::equals).isPresent()) {
        // a parent the batch refers to does not exist
    }
}
```

### Booking

An account belongs to a registry party and has a class; a journal entry's postings net to zero
per asset. Amounts are integers in the asset's minor units, as strings. A position's `balance` is
its credits less its debits, and `normalBalance` is the balance on the class's normal side.

```java
subledger.getOrCreateBook(new BookInput().name("primary"));
subledger.getOrCreateAccount("primary",
        new AccountInput().name("alice").ownerUrn("alice")
                .accountClass(AccountInput.AccountClassEnum.LIABILITY));

// The entry's name is its identity in the book, so a replay changes nothing.
var posted = subledger.postJournalEntryIfAbsent("primary", new JournalEntryInput().name("wire-42").type("deposit")
        .postings(List.of(
                new PostingInput().accountUrn("cash").assetUrn("USD").direction(PostingInput.DirectionEnum.DEBIT)
                        .amount("10000").effectiveTime("2026-01-01T00:00:00Z"),
                new PostingInput().accountUrn("alice").assetUrn("USD").direction(PostingInput.DirectionEnum.CREDIT)
                        .amount("10000").effectiveTime("2026-01-01T00:00:00Z"))));

Optional<Position> alice = subledger.getPosition("primary",
        SubledgerClient.accountUrn("primary", "alice"), SubledgerClient.assetUrn("USD"));
```

### Sample

[`samples/subledger-erc20-indexer`](../samples/subledger-erc20-indexer) is a workflow engine
provider that indexes an ERC-20 contract's transfers into the Subledger with the bulk upsert
builder.

### Install

```kotlin
implementation("io.kaleido:subledger-sdk:<version>")
```
