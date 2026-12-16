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

import io.kaleido.sdk.subledger.model.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static io.kaleido.sdk.subledger.BulkModule.*;

/**
 * A collection in a bulk body, with the type it is written as and the type it is read as. A
 * scoped section is written and queried under a root (a book, a chain, a token, a transaction
 * type or a store) and takes one entry per root; the others take a single entry.
 *
 * @param <I> the type of an item a bulk upsert writes to the section; {@code Void} for a section
 *            that can only be queried
 * @param <O> the type of a row the section returns
 */
public abstract sealed class Section<I, O> permits Section.Unscoped, Section.Scoped {

    // Each section adds itself here as it is made, so this is declared before them.
    private static final List<Section<?, ?>> VALUES = new ArrayList<>();

    // ── Registry: not under a root.
    public static final Unscoped<AssetInput, Asset> REGISTRY_ASSETS =
            unscoped(REGISTRY, "assets", AssetInput.class, Asset.class, "name");
    public static final Unscoped<ContractInput, Contract> REGISTRY_CONTRACTS =
            unscoped(REGISTRY, "contracts", ContractInput.class, Contract.class, "name");
    public static final Unscoped<PartyInput, Party> REGISTRY_PARTIES =
            unscoped(REGISTRY, "parties", PartyInput.class, Party.class, "parentPartyUrn", "name");
    public static final Unscoped<WalletInput, Wallet> REGISTRY_WALLETS =
            unscoped(REGISTRY, "wallets", WalletInput.class, Wallet.class, "parentWalletUrn", "name");
    public static final Unscoped<AssetIdentifierInput, AssetIdentifier> REGISTRY_ASSET_IDENTIFIERS =
            unscoped(REGISTRY, "assetIdentifiers", AssetIdentifierInput.class, AssetIdentifier.class, "value");
    public static final Unscoped<ContractIdentifierInput, ContractIdentifier> REGISTRY_CONTRACT_IDENTIFIERS =
            unscoped(REGISTRY, "contractIdentifiers", ContractIdentifierInput.class, ContractIdentifier.class, "value");
    public static final Unscoped<PartyIdentifierInput, PartyIdentifier> REGISTRY_PARTY_IDENTIFIERS =
            unscoped(REGISTRY, "partyIdentifiers", PartyIdentifierInput.class, PartyIdentifier.class, "value");
    public static final Unscoped<WalletIdentifierInput, WalletIdentifier> REGISTRY_WALLET_IDENTIFIERS =
            unscoped(REGISTRY, "walletIdentifiers", WalletIdentifierInput.class, WalletIdentifier.class, "value");

    // ── Accounting: all but books are under a book, by bookUrn.
    public static final Unscoped<BookInput, Book> ACCOUNTING_BOOKS =
            unscoped(ACCOUNTING, "books", BookInput.class, Book.class, "name");
    public static final Scoped<AccountInput, Account> ACCOUNTING_ACCOUNTS =
            scoped(ACCOUNTING, "accounts", AccountInput.class, Account.class, "parentAccountUrn", "name");
    public static final Scoped<HoldInput, Hold> ACCOUNTING_HOLDS =
            scoped(ACCOUNTING, "holds", HoldInput.class, Hold.class, "name");
    public static final Scoped<HoldReleaseInput, HoldRelease> ACCOUNTING_HOLD_RELEASES =
            scoped(ACCOUNTING, "holdReleases", HoldReleaseInput.class, HoldRelease.class, "holdUrn");
    public static final Scoped<JournalEntryInput, JournalEntry> ACCOUNTING_JOURNAL_ENTRIES =
            scoped(ACCOUNTING, "journalEntries", JournalEntryInput.class, JournalEntry.class, "name");
    public static final Scoped<WalletAssignmentInput, WalletAssignment> ACCOUNTING_WALLET_ASSIGNMENTS =
            scoped(ACCOUNTING, "walletAssignments", WalletAssignmentInput.class, WalletAssignment.class, "name");
    public static final Scoped<WalletUnassignmentInput, WalletUnassignment> ACCOUNTING_WALLET_UNASSIGNMENTS =
            scoped(ACCOUNTING, "walletUnassignments", WalletUnassignmentInput.class, WalletUnassignment.class, "walletAssignmentUrn");
    /** Query only. */
    public static final Scoped<Void, Position> ACCOUNTING_POSITIONS =
            queryOnly(ACCOUNTING, "positions", Position.class);
    /** Query only. */
    public static final Scoped<Void, Posting> ACCOUNTING_POSTINGS =
            queryOnly(ACCOUNTING, "postings", Posting.class);

    // ── Blockchain: all but chains are under a chain, by chainUrn.
    public static final Unscoped<ChainInput, Chain> BLOCKCHAIN_CHAINS =
            unscoped(BLOCKCHAIN, "chains", ChainInput.class, Chain.class, "name");
    public static final Scoped<ChainAccountInput, ChainAccount> BLOCKCHAIN_ACCOUNTS =
            scoped(BLOCKCHAIN, "accounts", ChainAccountInput.class, ChainAccount.class, "name");
    public static final Scoped<BlockInput, Block> BLOCKCHAIN_BLOCKS =
            scoped(BLOCKCHAIN, "blocks", BlockInput.class, Block.class, "name");
    public static final Scoped<DeploymentInput, Deployment> BLOCKCHAIN_DEPLOYMENTS =
            scoped(BLOCKCHAIN, "deployments", DeploymentInput.class, Deployment.class, "name");
    public static final Scoped<ChainEventInput, ChainEvent> BLOCKCHAIN_EVENTS =
            scoped(BLOCKCHAIN, "events", ChainEventInput.class, ChainEvent.class, "transactionUrn", "name");
    public static final Scoped<StateInput, State> BLOCKCHAIN_STATES =
            scoped(BLOCKCHAIN, "states", StateInput.class, State.class, "name");
    public static final Scoped<StateArchivalInput, StateArchival> BLOCKCHAIN_STATE_ARCHIVALS =
            scoped(BLOCKCHAIN, "stateArchivals", StateArchivalInput.class, StateArchival.class, "stateUrn");
    public static final Scoped<ChainTransactionInput, ChainTransaction> BLOCKCHAIN_TRANSACTIONS =
            scoped(BLOCKCHAIN, "transactions", ChainTransactionInput.class, ChainTransaction.class, "name");

    // ── Token: all but tokens are under a token, by tokenUrn.
    public static final Unscoped<TokenInput, Token> TOKEN_TOKENS =
            unscoped(TOKEN, "tokens", TokenInput.class, Token.class, "name");
    public static final Scoped<CoinInput, Coin> TOKEN_COINS =
            scoped(TOKEN, "coins", CoinInput.class, Coin.class, "name");
    public static final Scoped<CoinSpendInput, CoinSpend> TOKEN_COIN_SPENDS =
            scoped(TOKEN, "coinSpends", CoinSpendInput.class, CoinSpend.class, "coinUrn");
    public static final Scoped<LockInput, Lock> TOKEN_LOCKS =
            scoped(TOKEN, "locks", LockInput.class, Lock.class, "name");
    public static final Scoped<LockReleaseInput, LockRelease> TOKEN_LOCK_RELEASES =
            scoped(TOKEN, "lockReleases", LockReleaseInput.class, LockRelease.class, "lockUrn");
    public static final Scoped<TransferInput, Transfer> TOKEN_TRANSFERS =
            scoped(TOKEN, "transfers", TransferInput.class, Transfer.class, "name");
    /** Query only. */
    public static final Scoped<Void, Balance> TOKEN_BALANCES =
            queryOnly(TOKEN, "balances", Balance.class);
    /** Query only. */
    public static final Scoped<Void, BalanceChange> TOKEN_BALANCE_CHANGES =
            queryOnly(TOKEN, "balanceChanges", BalanceChange.class);

    // ── Lifecycle: all but transaction types and signals are under a transaction type, by transactionTypeUrn.
    public static final Unscoped<TransactionTypeInput, TransactionType> LIFECYCLE_TRANSACTION_TYPES =
            unscoped(LIFECYCLE, "transactionTypes", TransactionTypeInput.class, TransactionType.class, "name");
    public static final Unscoped<SignalInput, Signal> LIFECYCLE_SIGNALS =
            unscoped(LIFECYCLE, "signals", SignalInput.class, Signal.class, "idempotencyKey");
    public static final Scoped<TransactionInput, Transaction> LIFECYCLE_TRANSACTIONS =
            scoped(LIFECYCLE, "transactions", TransactionInput.class, Transaction.class, "name");
    public static final Scoped<TransactionOutcomeInput, TransactionOutcome> LIFECYCLE_TRANSACTION_OUTCOMES =
            scoped(LIFECYCLE, "transactionOutcomes", TransactionOutcomeInput.class, TransactionOutcome.class, "transactionUrn");
    public static final Scoped<StepInput, Step> LIFECYCLE_STEPS =
            scoped(LIFECYCLE, "steps", StepInput.class, Step.class, "transactionUrn", "name");
    public static final Scoped<StepStartInput, StepStart> LIFECYCLE_STEP_STARTS =
            scoped(LIFECYCLE, "stepStarts", StepStartInput.class, StepStart.class, "stepUrn");
    public static final Scoped<StepOutcomeInput, StepOutcome> LIFECYCLE_STEP_OUTCOMES =
            scoped(LIFECYCLE, "stepOutcomes", StepOutcomeInput.class, StepOutcome.class, "stepUrn");
    public static final Scoped<LegInput, Leg> LIFECYCLE_LEGS =
            scoped(LIFECYCLE, "legs", LegInput.class, Leg.class, "transactionUrn", "name");
    public static final Scoped<ConditionInput, Condition> LIFECYCLE_CONDITIONS =
            scoped(LIFECYCLE, "conditions", ConditionInput.class, Condition.class, "transactionUrn", "name");
    public static final Scoped<StateTransitionInput, StateTransition> LIFECYCLE_STATE_TRANSITIONS =
            scoped(LIFECYCLE, "stateTransitions", StateTransitionInput.class, StateTransition.class,
                    "transactionUrn", "name");
    /** Query only. */
    public static final Scoped<Void, Event> LIFECYCLE_EVENTS =
            queryOnly(LIFECYCLE, "events", Event.class);

    // ── Data: all but stores are under a store, by storeUrn.
    public static final Unscoped<StoreInput, Store> DATA_STORES =
            unscoped(DATA, "stores", StoreInput.class, Store.class, "name");
    public static final Scoped<FolderInput, Folder> DATA_FOLDERS =
            scoped(DATA, "folders", FolderInput.class, Folder.class, "parentFolderUrn", "name");
    public static final Scoped<DataItemInput, DataItem> DATA_ITEMS =
            scoped(DATA, "items", DataItemInput.class, DataItem.class, "folderUrn", "name");

    private final BulkModule module;
    private final String key;
    private final boolean scoped;
    private final Class<I> inputType;
    private final Class<O> outputType;
    private final List<String> identity;

    /** A section with a single entry, not under a root. Its rows are told apart by {@code identity}. */
    private static <I, O> Unscoped<I, O> unscoped(BulkModule module, String key, Class<I> inputType,
            Class<O> outputType, String... identity) {
        return new Unscoped<>(module, key, inputType, outputType, identity);
    }

    /** A section with an entry per root. Its rows are told apart, within a root, by {@code identity}. */
    private static <I, O> Scoped<I, O> scoped(BulkModule module, String key, Class<I> inputType,
            Class<O> outputType, String... identity) {
        return new Scoped<>(module, key, inputType, outputType, identity);
    }

    /** A section under a root that a bulk query reads and a bulk upsert cannot write. */
    private static <O> Scoped<Void, O> queryOnly(BulkModule module, String key, Class<O> outputType) {
        return new Scoped<>(module, key, Void.class, outputType);
    }

    private Section(BulkModule module, String key, boolean scoped, Class<I> inputType, Class<O> outputType,
            String... identity) {
        this.module = module;
        this.key = key;
        this.scoped = scoped;
        this.inputType = inputType;
        this.outputType = outputType;
        this.identity = List.of(identity);
        VALUES.add(this);
    }

    /** Every section. */
    public static List<Section<?, ?>> values() {
        return Collections.unmodifiableList(VALUES);
    }

    public BulkModule module() {
        return module;
    }

    /** The section's field in its module. */
    public String key() {
        return key;
    }

    /** Whether the section is written and queried under a root. */
    public boolean scoped() {
        return scoped;
    }

    /** Whether a bulk upsert can write the section; the others can only be queried. */
    public boolean writable() {
        return !identity.isEmpty();
    }

    /** The type of an item a bulk upsert writes; {@code Void} for a query-only section. */
    public Class<I> inputType() {
        return inputType;
    }

    /** The type of a row the section returns. */
    public Class<O> outputType() {
        return outputType;
    }

    /** The item fields that identify a row within its root, empty for a query-only section. */
    public List<String> identity() {
        return identity;
    }

    /** The section's path in a bulk body, such as {@code accounting.journalEntries}. */
    public String path() {
        return module.key() + "." + key;
    }

    @Override
    public String toString() {
        return path();
    }

    /** Checks that {@code root} is given exactly when the section is scoped. */
    void checkRoot(String root) {
        if (scoped && (root == null || root.isEmpty())) {
            throw new IllegalArgumentException(path() + " needs a " + module.rootField());
        }
        if (!scoped && root != null) {
            throw new IllegalArgumentException(path() + " is not written or queried under a root");
        }
    }

    void checkWritable() {
        if (!writable()) {
            throw new IllegalArgumentException(path() + " can only be queried");
        }
    }

    /**
     * A section that is not under a root, such as assets or books: a bulk body has one entry
     * for it.
     *
     * @param <I> the type of an item written to the section
     * @param <O> the type of a row the section returns
     */
    public static final class Unscoped<I, O> extends Section<I, O> {
        private Unscoped(BulkModule module, String key, Class<I> inputType, Class<O> outputType,
                String... identity) {
            super(module, key, false, inputType, outputType, identity);
        }
    }

    /**
     * A section under a root (a book, a chain, a token, a transaction type or a store): a bulk body has
     * an entry for it per root, so its methods take the root.
     *
     * @param <I> the type of an item written to the section; {@code Void} when it is query only
     * @param <O> the type of a row the section returns
     */
    public static final class Scoped<I, O> extends Section<I, O> {
        private Scoped(BulkModule module, String key, Class<I> inputType, Class<O> outputType,
                String... identity) {
            super(module, key, true, inputType, outputType, identity);
        }
    }
}
