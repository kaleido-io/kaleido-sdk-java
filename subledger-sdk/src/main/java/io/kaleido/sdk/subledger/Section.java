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

import io.kaleido.sdk.subledger.model.Account;
import io.kaleido.sdk.subledger.model.AccountInput;
import io.kaleido.sdk.subledger.model.Asset;
import io.kaleido.sdk.subledger.model.AssetIdentifier;
import io.kaleido.sdk.subledger.model.AssetIdentifierInput;
import io.kaleido.sdk.subledger.model.AssetInput;
import io.kaleido.sdk.subledger.model.Balance;
import io.kaleido.sdk.subledger.model.BalanceChange;
import io.kaleido.sdk.subledger.model.Block;
import io.kaleido.sdk.subledger.model.BlockInput;
import io.kaleido.sdk.subledger.model.Book;
import io.kaleido.sdk.subledger.model.BookInput;
import io.kaleido.sdk.subledger.model.Chain;
import io.kaleido.sdk.subledger.model.ChainAccount;
import io.kaleido.sdk.subledger.model.ChainAccountInput;
import io.kaleido.sdk.subledger.model.ChainEvent;
import io.kaleido.sdk.subledger.model.ChainEventInput;
import io.kaleido.sdk.subledger.model.ChainInput;
import io.kaleido.sdk.subledger.model.ChainTransaction;
import io.kaleido.sdk.subledger.model.ChainTransactionInput;
import io.kaleido.sdk.subledger.model.Coin;
import io.kaleido.sdk.subledger.model.CoinInput;
import io.kaleido.sdk.subledger.model.CoinSpend;
import io.kaleido.sdk.subledger.model.CoinSpendInput;
import io.kaleido.sdk.subledger.model.Condition;
import io.kaleido.sdk.subledger.model.ConditionInput;
import io.kaleido.sdk.subledger.model.Contract;
import io.kaleido.sdk.subledger.model.ContractIdentifier;
import io.kaleido.sdk.subledger.model.ContractIdentifierInput;
import io.kaleido.sdk.subledger.model.ContractInput;
import io.kaleido.sdk.subledger.model.Deployment;
import io.kaleido.sdk.subledger.model.DeploymentInput;
import io.kaleido.sdk.subledger.model.Event;
import io.kaleido.sdk.subledger.model.Hold;
import io.kaleido.sdk.subledger.model.HoldInput;
import io.kaleido.sdk.subledger.model.HoldRelease;
import io.kaleido.sdk.subledger.model.HoldReleaseInput;
import io.kaleido.sdk.subledger.model.JournalEntry;
import io.kaleido.sdk.subledger.model.JournalEntryInput;
import io.kaleido.sdk.subledger.model.Leg;
import io.kaleido.sdk.subledger.model.LegInput;
import io.kaleido.sdk.subledger.model.Lock;
import io.kaleido.sdk.subledger.model.LockInput;
import io.kaleido.sdk.subledger.model.LockRelease;
import io.kaleido.sdk.subledger.model.LockReleaseInput;
import io.kaleido.sdk.subledger.model.Party;
import io.kaleido.sdk.subledger.model.PartyIdentifier;
import io.kaleido.sdk.subledger.model.PartyIdentifierInput;
import io.kaleido.sdk.subledger.model.PartyInput;
import io.kaleido.sdk.subledger.model.Position;
import io.kaleido.sdk.subledger.model.Posting;
import io.kaleido.sdk.subledger.model.Signal;
import io.kaleido.sdk.subledger.model.SignalInput;
import io.kaleido.sdk.subledger.model.State;
import io.kaleido.sdk.subledger.model.StateArchival;
import io.kaleido.sdk.subledger.model.StateArchivalInput;
import io.kaleido.sdk.subledger.model.StateInput;
import io.kaleido.sdk.subledger.model.Step;
import io.kaleido.sdk.subledger.model.StepInput;
import io.kaleido.sdk.subledger.model.StepOutcome;
import io.kaleido.sdk.subledger.model.StepOutcomeInput;
import io.kaleido.sdk.subledger.model.StepStart;
import io.kaleido.sdk.subledger.model.StepStartInput;
import io.kaleido.sdk.subledger.model.Token;
import io.kaleido.sdk.subledger.model.TokenInput;
import io.kaleido.sdk.subledger.model.Transaction;
import io.kaleido.sdk.subledger.model.TransactionInput;
import io.kaleido.sdk.subledger.model.TransactionOutcome;
import io.kaleido.sdk.subledger.model.TransactionOutcomeInput;
import io.kaleido.sdk.subledger.model.TransactionType;
import io.kaleido.sdk.subledger.model.TransactionTypeInput;
import io.kaleido.sdk.subledger.model.Transfer;
import io.kaleido.sdk.subledger.model.TransferInput;
import io.kaleido.sdk.subledger.model.Wallet;
import io.kaleido.sdk.subledger.model.WalletAssignment;
import io.kaleido.sdk.subledger.model.WalletAssignmentInput;
import io.kaleido.sdk.subledger.model.WalletIdentifier;
import io.kaleido.sdk.subledger.model.WalletIdentifierInput;
import io.kaleido.sdk.subledger.model.WalletInput;
import io.kaleido.sdk.subledger.model.WalletUnassignment;
import io.kaleido.sdk.subledger.model.WalletUnassignmentInput;

import java.util.List;

/**
 * A collection in a bulk body, with the type it is written as and the type it is read as. A
 * scoped section is written and queried under a root (a book, a chain, a token or a transaction
 * type) and takes one entry per root; the others take a single entry.
 *
 * @param <I> the type of an item a bulk upsert writes to the section; {@code Void} for a section
 *            that can only be queried
 * @param <O> the type of a row the section returns
 */
public final class Section<I, O> {

    public static final Section<AssetInput, Asset> REGISTRY_ASSETS =
            new Section<>(BulkModule.REGISTRY, "assets", false, AssetInput.class, Asset.class, "name");
    public static final Section<ContractInput, Contract> REGISTRY_CONTRACTS =
            new Section<>(BulkModule.REGISTRY, "contracts", false, ContractInput.class, Contract.class, "name");
    public static final Section<PartyInput, Party> REGISTRY_PARTIES =
            new Section<>(BulkModule.REGISTRY, "parties", false, PartyInput.class, Party.class, "parentPartyUrn", "name");
    public static final Section<WalletInput, Wallet> REGISTRY_WALLETS =
            new Section<>(BulkModule.REGISTRY, "wallets", false, WalletInput.class, Wallet.class, "parentWalletUrn", "name");
    public static final Section<AssetIdentifierInput, AssetIdentifier> REGISTRY_ASSET_IDENTIFIERS =
            new Section<>(BulkModule.REGISTRY, "assetIdentifiers", false, AssetIdentifierInput.class, AssetIdentifier.class, "value");
    public static final Section<ContractIdentifierInput, ContractIdentifier> REGISTRY_CONTRACT_IDENTIFIERS =
            new Section<>(BulkModule.REGISTRY, "contractIdentifiers", false, ContractIdentifierInput.class, ContractIdentifier.class, "value");
    public static final Section<PartyIdentifierInput, PartyIdentifier> REGISTRY_PARTY_IDENTIFIERS =
            new Section<>(BulkModule.REGISTRY, "partyIdentifiers", false, PartyIdentifierInput.class, PartyIdentifier.class, "value");
    public static final Section<WalletIdentifierInput, WalletIdentifier> REGISTRY_WALLET_IDENTIFIERS =
            new Section<>(BulkModule.REGISTRY, "walletIdentifiers", false, WalletIdentifierInput.class, WalletIdentifier.class, "value");

    public static final Section<BookInput, Book> ACCOUNTING_BOOKS =
            new Section<>(BulkModule.ACCOUNTING, "books", false, BookInput.class, Book.class, "name");
    public static final Section<AccountInput, Account> ACCOUNTING_ACCOUNTS =
            new Section<>(BulkModule.ACCOUNTING, "accounts", true, AccountInput.class, Account.class, "parentAccountUrn", "name");
    public static final Section<HoldInput, Hold> ACCOUNTING_HOLDS =
            new Section<>(BulkModule.ACCOUNTING, "holds", true, HoldInput.class, Hold.class, "name");
    public static final Section<HoldReleaseInput, HoldRelease> ACCOUNTING_HOLD_RELEASES =
            new Section<>(BulkModule.ACCOUNTING, "holdReleases", true, HoldReleaseInput.class, HoldRelease.class, "holdUrn");
    public static final Section<JournalEntryInput, JournalEntry> ACCOUNTING_JOURNAL_ENTRIES =
            new Section<>(BulkModule.ACCOUNTING, "journalEntries", true, JournalEntryInput.class, JournalEntry.class, "name");
    public static final Section<WalletAssignmentInput, WalletAssignment> ACCOUNTING_WALLET_ASSIGNMENTS =
            new Section<>(BulkModule.ACCOUNTING, "walletAssignments", true, WalletAssignmentInput.class, WalletAssignment.class, "name");
    public static final Section<WalletUnassignmentInput, WalletUnassignment> ACCOUNTING_WALLET_UNASSIGNMENTS =
            new Section<>(BulkModule.ACCOUNTING, "walletUnassignments", true, WalletUnassignmentInput.class, WalletUnassignment.class, "walletAssignmentUrn");
    /** Query only. */
    public static final Section<Void, Position> ACCOUNTING_POSITIONS =
            new Section<>(BulkModule.ACCOUNTING, "positions", true, Void.class, Position.class);
    /** Query only. */
    public static final Section<Void, Posting> ACCOUNTING_POSTINGS =
            new Section<>(BulkModule.ACCOUNTING, "postings", true, Void.class, Posting.class);

    public static final Section<ChainInput, Chain> BLOCKCHAIN_CHAINS =
            new Section<>(BulkModule.BLOCKCHAIN, "chains", false, ChainInput.class, Chain.class, "name");
    public static final Section<ChainAccountInput, ChainAccount> BLOCKCHAIN_ACCOUNTS =
            new Section<>(BulkModule.BLOCKCHAIN, "accounts", true, ChainAccountInput.class, ChainAccount.class, "name");
    public static final Section<BlockInput, Block> BLOCKCHAIN_BLOCKS =
            new Section<>(BulkModule.BLOCKCHAIN, "blocks", true, BlockInput.class, Block.class, "name");
    public static final Section<DeploymentInput, Deployment> BLOCKCHAIN_DEPLOYMENTS =
            new Section<>(BulkModule.BLOCKCHAIN, "deployments", true, DeploymentInput.class, Deployment.class, "name");
    public static final Section<ChainEventInput, ChainEvent> BLOCKCHAIN_EVENTS =
            new Section<>(BulkModule.BLOCKCHAIN, "events", true, ChainEventInput.class, ChainEvent.class, "transactionUrn", "name");
    public static final Section<StateInput, State> BLOCKCHAIN_STATES =
            new Section<>(BulkModule.BLOCKCHAIN, "states", true, StateInput.class, State.class, "name");
    public static final Section<StateArchivalInput, StateArchival> BLOCKCHAIN_STATE_ARCHIVALS =
            new Section<>(BulkModule.BLOCKCHAIN, "stateArchivals", true, StateArchivalInput.class, StateArchival.class, "stateUrn");
    public static final Section<ChainTransactionInput, ChainTransaction> BLOCKCHAIN_TRANSACTIONS =
            new Section<>(BulkModule.BLOCKCHAIN, "transactions", true, ChainTransactionInput.class, ChainTransaction.class, "name");

    public static final Section<TokenInput, Token> TOKEN_TOKENS =
            new Section<>(BulkModule.TOKEN, "tokens", false, TokenInput.class, Token.class, "name");
    public static final Section<CoinInput, Coin> TOKEN_COINS =
            new Section<>(BulkModule.TOKEN, "coins", true, CoinInput.class, Coin.class, "name");
    public static final Section<CoinSpendInput, CoinSpend> TOKEN_COIN_SPENDS =
            new Section<>(BulkModule.TOKEN, "coinSpends", true, CoinSpendInput.class, CoinSpend.class, "coinUrn");
    public static final Section<LockInput, Lock> TOKEN_LOCKS =
            new Section<>(BulkModule.TOKEN, "locks", true, LockInput.class, Lock.class, "name");
    public static final Section<LockReleaseInput, LockRelease> TOKEN_LOCK_RELEASES =
            new Section<>(BulkModule.TOKEN, "lockReleases", true, LockReleaseInput.class, LockRelease.class, "lockUrn");
    public static final Section<TransferInput, Transfer> TOKEN_TRANSFERS =
            new Section<>(BulkModule.TOKEN, "transfers", true, TransferInput.class, Transfer.class, "name");
    /** Query only. */
    public static final Section<Void, Balance> TOKEN_BALANCES =
            new Section<>(BulkModule.TOKEN, "balances", true, Void.class, Balance.class);
    /** Query only. */
    public static final Section<Void, BalanceChange> TOKEN_BALANCE_CHANGES =
            new Section<>(BulkModule.TOKEN, "balanceChanges", true, Void.class, BalanceChange.class);

    public static final Section<TransactionTypeInput, TransactionType> LIFECYCLE_TRANSACTION_TYPES =
            new Section<>(BulkModule.LIFECYCLE, "transactionTypes", false, TransactionTypeInput.class, TransactionType.class, "name");
    public static final Section<SignalInput, Signal> LIFECYCLE_SIGNALS =
            new Section<>(BulkModule.LIFECYCLE, "signals", false, SignalInput.class, Signal.class, "idempotencyKey");
    public static final Section<TransactionInput, Transaction> LIFECYCLE_TRANSACTIONS =
            new Section<>(BulkModule.LIFECYCLE, "transactions", true, TransactionInput.class, Transaction.class, "name");
    public static final Section<TransactionOutcomeInput, TransactionOutcome> LIFECYCLE_TRANSACTION_OUTCOMES =
            new Section<>(BulkModule.LIFECYCLE, "transactionOutcomes", true, TransactionOutcomeInput.class, TransactionOutcome.class, "transactionUrn");
    public static final Section<StepInput, Step> LIFECYCLE_STEPS =
            new Section<>(BulkModule.LIFECYCLE, "steps", true, StepInput.class, Step.class, "transactionUrn", "name");
    public static final Section<StepStartInput, StepStart> LIFECYCLE_STEP_STARTS =
            new Section<>(BulkModule.LIFECYCLE, "stepStarts", true, StepStartInput.class, StepStart.class, "stepUrn");
    public static final Section<StepOutcomeInput, StepOutcome> LIFECYCLE_STEP_OUTCOMES =
            new Section<>(BulkModule.LIFECYCLE, "stepOutcomes", true, StepOutcomeInput.class, StepOutcome.class, "stepUrn");
    public static final Section<LegInput, Leg> LIFECYCLE_LEGS =
            new Section<>(BulkModule.LIFECYCLE, "legs", true, LegInput.class, Leg.class, "transactionUrn", "name");
    public static final Section<ConditionInput, Condition> LIFECYCLE_CONDITIONS =
            new Section<>(BulkModule.LIFECYCLE, "conditions", true, ConditionInput.class, Condition.class, "transactionUrn", "name");
    /** Query only. */
    public static final Section<Void, Event> LIFECYCLE_EVENTS =
            new Section<>(BulkModule.LIFECYCLE, "events", true, Void.class, Event.class);

    private static final List<Section<?, ?>> VALUES = List.of(
            REGISTRY_ASSETS, REGISTRY_CONTRACTS, REGISTRY_PARTIES,
            REGISTRY_WALLETS, REGISTRY_ASSET_IDENTIFIERS, REGISTRY_CONTRACT_IDENTIFIERS,
            REGISTRY_PARTY_IDENTIFIERS, REGISTRY_WALLET_IDENTIFIERS, ACCOUNTING_BOOKS,
            ACCOUNTING_ACCOUNTS, ACCOUNTING_HOLDS, ACCOUNTING_HOLD_RELEASES,
            ACCOUNTING_JOURNAL_ENTRIES, ACCOUNTING_WALLET_ASSIGNMENTS, ACCOUNTING_WALLET_UNASSIGNMENTS,
            ACCOUNTING_POSITIONS, ACCOUNTING_POSTINGS, BLOCKCHAIN_CHAINS,
            BLOCKCHAIN_ACCOUNTS, BLOCKCHAIN_BLOCKS, BLOCKCHAIN_DEPLOYMENTS,
            BLOCKCHAIN_EVENTS, BLOCKCHAIN_STATES, BLOCKCHAIN_STATE_ARCHIVALS,
            BLOCKCHAIN_TRANSACTIONS, TOKEN_TOKENS, TOKEN_COINS,
            TOKEN_COIN_SPENDS, TOKEN_LOCKS, TOKEN_LOCK_RELEASES,
            TOKEN_TRANSFERS, TOKEN_BALANCES, TOKEN_BALANCE_CHANGES,
            LIFECYCLE_TRANSACTION_TYPES, LIFECYCLE_SIGNALS, LIFECYCLE_TRANSACTIONS,
            LIFECYCLE_TRANSACTION_OUTCOMES, LIFECYCLE_STEPS, LIFECYCLE_STEP_STARTS,
            LIFECYCLE_STEP_OUTCOMES, LIFECYCLE_LEGS, LIFECYCLE_CONDITIONS,
            LIFECYCLE_EVENTS);

    private final BulkModule module;
    private final String key;
    private final boolean scoped;
    private final Class<I> inputType;
    private final Class<O> outputType;
    private final List<String> identity;

    private Section(BulkModule module, String key, boolean scoped, Class<I> inputType, Class<O> outputType,
            String... identity) {
        this.module = module;
        this.key = key;
        this.scoped = scoped;
        this.inputType = inputType;
        this.outputType = outputType;
        this.identity = List.of(identity);
    }

    /** Every section. */
    public static List<Section<?, ?>> values() {
        return VALUES;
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
}
