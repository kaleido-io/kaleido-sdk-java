# Kaleido Subledger SDK

A typed client for the Subledger's accounting API: books, accounts, journal entries and
positions. It is built on [`core-sdk`](../core-sdk/README.md)'s `ServiceClient`, so it reaches the
Subledger the same way through a hosted or a non-hosted binding.

### Creating a client

```java
// Inside a workflow engine provider, as the user behind the request:
var subledger = new SubledgerClient(context.serviceClientOptions("subledger", authRef));

// Outside one, from the subledger binding in KALEIDO_CONFIG_FILE:
var subledger = SubledgerClient.fromConfig();
```

### Booking

An account belongs to a registry party and has a class; a journal entry's postings net to zero
per asset. Amounts are integers in the asset's minor units, as strings. A position's `balance` is
its credits less its debits, and `normalBalance` is the balance on the class's normal side.

```java
subledger.getOrCreateBook(BookInput.named("primary"));
subledger.getOrCreateAccount("primary", AccountInput.of("alice", "alice", AccountClass.LIABILITY));

// The entry's name is its identity in the book, so a replay changes nothing.
var posted = subledger.postJournalEntryIfAbsent("primary", JournalEntryInput.of("wire-42", "deposit", List.of(
        PostingInput.debit("cash", "USD", "10000", "2026-01-01T00:00:00Z"),
        PostingInput.credit("alice", "USD", "10000", "2026-01-01T00:00:00Z"))));

Optional<Position> alice = subledger.getPosition("primary",
        SubledgerClient.accountUrn("primary", "alice"), SubledgerClient.assetUrn("USD"));
```

### Install

```kotlin
implementation("io.kaleido:subledger-sdk:<version>")
```
