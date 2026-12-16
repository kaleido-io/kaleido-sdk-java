# Kaleido Subledger SDK

A typed client for the Subledger: bulk upsert and bulk query across every collection, the
accounting API's books, accounts, journal entries and positions, and a state machine that drives
a transaction type's lifecycle. It is built on [`core-sdk`](../core-sdk/README.md)'s `ServiceClient`, so it reaches the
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

### Lifecycle state machines

The lifecycle module records each transaction through its life, up to its outcome: its state
transitions, steps, legs and conditions. `io.kaleido.sdk.subledger.statemachine` holds a state
machine that decides a transaction type's steps and their order from the transaction's lifecycle
events. It follows the state machine of the TypeScript SDK, with the same vocabulary and the same
rows, so either can drive a transaction type.

```java
import static io.kaleido.sdk.subledger.statemachine.Next.go;

StateMachine<Void> transfer = StateMachine.<Void>define()
        .initial(go("accepted"))
        .state("accepted", state -> state
                .step("debit")
                .step("notify", input -> input.updatedTransaction().labels().containsKey("notify"))
                .then(go("completed")))
        .finalState("completed", Outcome.COMPLETED)
        .finalState("failed", Outcome.FAILED)
        .onStepFailed(StateMachine.ANY_STEP, go("failed"))
        .build();
```

The machine dispatches a step by adding it to the transaction. A runner, such as a workflow,
picks the step up from its `step-added` event, does the work, and writes the step's outcome; the
machine then adds the next step, or moves the transaction on. It also records what a user sees of
the plan: a state transition for each move, holding the chosen steps and the states expected to
follow, and the diagram `mermaid()` draws.

#### Definition

- A **state** is something that has become true of the transaction, such as `accepted` or
  `settled`, rather than an activity.
- A **step** is a unit of work to be done. Its row asks for the work, and its outcome records
  that the work ended.

| Builder method | Declares |
| --- | --- |
| `initial(go(state))`, `initial(to, run)` | The transition a transaction takes on its first evaluation |
| `state(name, s -> ...)` | A state a transaction passes through: its steps, its `then`, and its transitions |
| `finalState(name, outcome)` | A state that concludes the transaction, `COMPLETED` or `FAILED`, on entry |
| `onConditionSignaled`, `onStepFailed` | Transitions that apply in every non-final state, tried after the state's own |
| `transactionFilter`, `expectedStates`, `prepareStep` | Options, described below |

The same definition can be written as one nested expression, in the shape of the machine, as
the TypeScript SDK's definition is. `define(machine -> ...)` builds the machine, a `states` block
holds its states and an `on` block its transitions:

```java
StateMachine<Void> transfer = StateMachine.define(machine -> machine
        .initial(go("accepted"))
        .states(states -> states
                .state("accepted", state -> state
                        .step("debit")
                        .step("notify", input -> input.updatedTransaction().labels().containsKey("notify"))
                        .then(go("completed")))
                .finalState("completed", Outcome.COMPLETED)
                .finalState("failed", Outcome.FAILED))
        .on(on -> on
                .stepFailed(StateMachine.ANY_STEP, go("failed"))));
```

In an `on` block the transitions are `conditionSignaled`, `stepFailed` and, in a state's,
`stepOutcome`. The blocks are the same builder, so the two styles can be mixed, and the config
type comes from the variable the machine is assigned to.

States are kept in the order declared, which is their display order. `build()` throws
`IllegalArgumentException` for a definition that cannot work: a transition to an unknown state,
steps without a `then` or a `then` without steps, a step declared twice in a state, or a
transition keyed by a step it can never match.

A state either works or waits. A state with steps runs them, then moves on through its `then`.
A state without steps has no `then`, and waits for an event.

Transitions are declared by type of event, each keyed by name:

| Method | Keyed by | Runs on | Where |
| --- | --- | --- | --- |
| `onConditionSignaled` | a condition's name | a signal meeting the transaction's condition of that name | state and machine |
| `onStepFailed` | a step's name, or `ANY_STEP` | the failed outcome of a step added in the current state | state and machine |
| `onStepOutcome` | a step's name, or `ANY_STEP` | a step's outcome, completed or failed, whichever state added the step | state |

```java
.state("payee-committed", state -> state
        .steps("delegate", "commit")
        .then(go("committed"))
        .onStepFailed("commit", Transition.to(List.of("committed", "recalled"), this::commitFailed))
        .onConditionSignaled("settled", Transition.to(List.of("settled"), this::bookSettlement)))
```

For a step's outcome, the machine tries, in order: the state's `onStepFailed` for the step, its
`onStepOutcome` for the step, its `onStepFailed` for any step, its `onStepOutcome` for any step,
then the machine's `onStepFailed` for the step and for any step. The first that does not pass
handles the outcome; a completed outcome it does not move on from then starts the state's next
step.

A transition is one of:

| Transition | Use |
| --- | --- |
| `Transition.to(states, (ctx, input) -> ...)` | Decides when it runs, and may move to one of `states`; a move to any other throws |
| `Transition.staying((ctx, input) -> ...)` | Never moves: it returns `stay()` or `pass()` |
| a result, such as `go("settled")` | Always the same result |

and returns one of:

| Result | Effect |
| --- | --- |
| `go(state)`, `go(state, outcome)` | Moves to `state`, and for a final state writes `outcome` |
| `stay()` | Keeps the current state |
| `pass()` | Passes the event to the next matching transition, dropping what this one added |

A transition receives a context and an input. The context holds the handler's config, a reader
of the subledger, the builder for the rows the transition writes, and the machine. The input is
the transaction as read before the event, its state, the event, the signal of a
`condition-signaled` event, and `updatedTransaction`: the transaction's labels and leg names,
including those written earlier in the event's evaluation. The builder cannot be executed: its
rows are written with the move, in one request.

#### Steps

A state's steps run one at a time, in the order declared. Entering the state adds the first,
each completion adds the next, and the state's `then` runs after the last.

- `step(name, when)` runs the step only when `when` agrees. Each `when` is asked once, on
  entering the state; the steps chosen are recorded in the `plannedSteps` of the state transition
  that entered it. With no step chosen, `then` runs on entry, so a transaction can pass through
  several states in one evaluation.
- `step(name, prepare)` gives the step its labels and info when the machine adds it, so it can
  read what earlier steps recorded. A runner can take its input from them.
- `prepareStep` on the machine then adds labels or info to every step. It cannot rename one.

When a step fails, the state's later steps are not added. The outcome of a step from a state the
transaction has already left neither adds a step nor reaches an `onStepFailed`; only an
`onStepOutcome` sees it. A step that another state already added cannot be added again: the
evaluation throws.

Where a step's effect lands later and another source records it, such as a chain transaction an
indexer records, the step stays open until a transition on that evidence concludes it with
`StateMachine.concludeStep(ctx, transaction, event, step, outcome)`.

#### Entering a state

An active transaction's first evaluation, on its `transaction-created` event, takes the initial
transition. Until then the transaction ignores every other event. A transaction that concluded
without a state is ignored, so a stream replayed from its start does not restart it.

Each move writes a state transition, which sets the transaction's `state`. It is named after the
event and the state entered and caused by the event, and its info is a `StateTransitionInfo`: the
path of the transition that made the move (`initial`, `then`, or a path such as
`stepOutcome.report`), the `plannedSteps` and the `expectedStates`.
`StateTransitionInfo.parse(transition.getInfo())` reads one.

Entering a final state concludes the transaction with the state's status and the move's outcome,
such as its error. A move to a state that is not final cannot give an outcome.

`expectedStates` lists, in declared order, the states expected to follow: from a state that can
reach a completed final state, the reachable states that can also complete; from one that
cannot, the reachable states that cannot. `findExpectedStates(state, ignore...)` computes it, and
the `expectedStates` option replaces the rule.

#### Reading evidence

A transition decides from its transaction, as read before the event, and from evidence it reads
through `ctx.subledger()`. Other writers keep writing while the machine runs, so prefer reads
that give the same answer when the event is delivered again: rows named by URN, from the signal's
info, a step's outcome or the transaction's own labels, over a search by filter. Data that
changes, such as a position, can change between a transition's read and the landing of its rows,
so a check on it holds only where the write itself enforces it.

#### Running a machine

A machine is driven from a workflow engine event processor. `StateMachines.handleEvents` reads
each event's transaction, evaluates it with the first machine whose `transactionFilter` accepts
the transaction, and writes the result:

```java
WorkflowEngineClient.fromConfigFile()
        .eventProcessor("payments", EventProcessorDef.of((ctx, events) -> {
            var subledger = new SubledgerClient(ctx.getServiceClientOptions("subledger"));
            StateMachines.handleEvents(null, subledger, List.of(payment),
                    events.stream().map(e -> JSON.MAPPER.convertValue(e.data(), Event.class)).toList());
        }))
        .start();
```

`machine.evaluate(ctx, transaction, event, signal)` is the step underneath: it writes nothing and
returns the rows for one event, or empty when the event changes nothing.

What the machine relies on, and what it gives:

- The host delivers each transaction's events in order, one at a time, at least once, and
  acknowledges an event only after its write has landed. The machine holds nothing between
  events and does not enforce this itself.
- Every row is written `create_or_ignore` under a name taken from the event or the definition, so
  evaluating an event again writes nothing new, as long as the transaction is still in the state
  the event was first evaluated in.
- A move names the state it leaves, and the service refuses it when the transaction is no longer
  there. A stay, such as adding the next step, has no such check.
- A failed read or write, or a transition that throws, ends the batch at that event:
  `handleEvents` lets it through, for the host to deliver the batch again. A transition that
  breaks its own definition throws `StateMachineException`.
- An event whose transaction cannot be read is logged and skipped.

The processor and the step runners should consume separate streams: a step that waits for
something only the processor writes never finishes when both share one ordered stream.

A machine is immutable and can be shared between threads; the functions it is given must be safe
to call from any of them. The subledger SDK does not depend on the workflow engine SDK: the event
processor above is the only place the two meet.

### Samples

- [`samples/subledger-erc20-indexer`](../samples/subledger-erc20-indexer) is a workflow engine
  provider that indexes an ERC-20 contract's transfers into the Subledger with the bulk upsert
  builder.
- [`samples/lifecycle-state-machine-sample`](../samples/lifecycle-state-machine-sample) is a
  workflow engine provider that drives payment transactions with a state machine.

### Install

```kotlin
implementation("io.kaleido:subledger-sdk:<version>")
```
