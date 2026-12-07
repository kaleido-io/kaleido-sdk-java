# Subledger ERC-20 indexer sample

A workflow engine provider that indexes the `Transfer` events of one ERC-20 contract into the
Kaleido Subledger, using the [Subledger SDK](../../subledger-sdk/README.md).

## What it does

1. On startup it makes sure three rows exist in the Subledger, in one bulk upsert: the asset
   (named by the token's symbol), the chain, and the token on that chain.
2. It connects to your Workflow Engine as the provider `subledger-erc20-indexer` and registers
   an event processor named `erc20-indexer`.
3. For each batch of decoded EVM transactions it receives, it writes one bulk upsert holding,
   for every `Transfer(address,address,uint256)` of the contract:
   - the chain transaction, named by its hash;
   - a token transfer named `block/transactionIndex/logIndex`, with a balance change for each
     side: the amount taken from the sender and the amount given to the receiver. A mint has
     only the receiver's, a burn only the sender's.

The Subledger keeps each holder's balance of the token from those changes. Every row is written
with `create_or_ignore` under a name taken from the chain, so a batch that is delivered again
changes nothing.

The whole mapping is in
[`Erc20Indexer.java`](src/main/java/io/kaleido/subledger/sample/erc20/Erc20Indexer.java):

```java
builder.add(Section.BLOCKCHAIN_TRANSACTIONS, config.chain(), new ChainTransactionInput()
        .name(hash)
        .source(NAME)
        .info(Map.of("blockNumber", block)));
builder.add(Section.TOKEN_TRANSFERS, config.name(), new TransferInput()
        .name(block + "/" + txIndex + "/" + logIndex)
        .timestamp(timestamp)
        .originUrn(config.transactionUrn(hash))
        .balanceChanges(changes));
```

## Prerequisites

A Kaleido environment with:

- a **Workflow Engine** service;
- a **Subledger** service;
- an **EVM connector** for the chain the contract is on;
- the **ERC-20 contract** to index.

## Build

This is a standalone Gradle project, not part of the SDK build.

```bash
# Against the published SDK (needs a GitHub Packages PAT with read:packages)
GITHUB_ACTOR=<github-username> GITHUB_TOKEN=<pat> ./gradlew build

# Against the in-repo SDK checkout (this repo, for local development)
./gradlew -PsdkIncludeBuild=true build
```

The build runs the unit tests, which check the mapping from an event to the rows written
without calling any service.

## Run

```bash
cp config/config.sample.yaml config/config.yaml
# edit config/config.yaml: the Workflow Engine and Subledger URLs and credentials

export KALEIDO_CONFIG_FILE=config/config.yaml
export ERC20_CONTRACT_ADDRESS=0x...   # the contract to index
export ERC20_NAME=mytoken             # the token's name in the Subledger
export ERC20_SYMBOL=TKN               # its symbol, which also names its asset
export ERC20_DECIMALS=18
export ERC20_CHAIN=ethereum           # the chain's name in the Subledger
export ERC20_CHAIN_ID=1               # its EIP-155 chain id

./gradlew -PsdkIncludeBuild=true run
```

| Variable | Default | Description |
| --- | --- | --- |
| `ERC20_CONTRACT_ADDRESS` | (required) | The ERC-20 contract to index |
| `ERC20_NAME` | `erc20` | The token's name in the Subledger |
| `ERC20_SYMBOL` | `TKN` | The token's symbol, and the name of its asset |
| `ERC20_DECIMALS` | `18` | The token's decimals |
| `ERC20_CHAIN` | `ethereum` | The chain's name in the Subledger |
| `ERC20_CHAIN_ID` | `1` | The chain's EIP-155 id, recorded as `eip155:<id>` |

## Send it events

The indexer writes nothing until a stream delivers events to it. In the Workflow Engine, create
a stream of decoded EVM transactions from your EVM connector, with the contract's ABI, and set
its event processor to handler `erc20-indexer` of provider `subledger-erc20-indexer`.

## See what was indexed

Read the token's balances and latest transfers back with a bulk query:

```java
var subledger = SubledgerClient.fromConfig();
var found = subledger.bulkQuery(new BulkQuery()
        .query(Section.TOKEN_BALANCES, "mytoken", Query.create().limit(25))
        .query(Section.TOKEN_TRANSFERS, "mytoken", Query.create().sort("-created").limit(10))
        .includeChildren(true));

for (Balance balance : found.items(Section.TOKEN_BALANCES)) {
    System.out.println(balance.getHolder() + " " + balance.getBalance());
}
```

## Make it yours

- **Several contracts:** run one indexer for each, or drop the address check and name the token
  from the event's contract address.
- **Wallets:** a balance change records the holder's address as the chain gives it. Register a
  wallet with an `eip155` identifier for an address and the Subledger shows that wallet on its
  balances.
- **Other events:** extend `Erc20Indexer.index`.
