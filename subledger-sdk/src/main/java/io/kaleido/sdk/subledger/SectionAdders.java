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
//
// One method per collection of the bulk API. SectionMethodsTest checks these against Section.

package io.kaleido.sdk.subledger;

import io.kaleido.sdk.subledger.model.AccountInput;
import io.kaleido.sdk.subledger.model.AssetIdentifierInput;
import io.kaleido.sdk.subledger.model.AssetInput;
import io.kaleido.sdk.subledger.model.BlockInput;
import io.kaleido.sdk.subledger.model.BookInput;
import io.kaleido.sdk.subledger.model.ChainAccountInput;
import io.kaleido.sdk.subledger.model.ChainEventInput;
import io.kaleido.sdk.subledger.model.ChainInput;
import io.kaleido.sdk.subledger.model.ChainTransactionInput;
import io.kaleido.sdk.subledger.model.CoinInput;
import io.kaleido.sdk.subledger.model.CoinSpendInput;
import io.kaleido.sdk.subledger.model.ConditionInput;
import io.kaleido.sdk.subledger.model.ContractIdentifierInput;
import io.kaleido.sdk.subledger.model.ContractInput;
import io.kaleido.sdk.subledger.model.DeploymentInput;
import io.kaleido.sdk.subledger.model.HoldInput;
import io.kaleido.sdk.subledger.model.HoldReleaseInput;
import io.kaleido.sdk.subledger.model.JournalEntryInput;
import io.kaleido.sdk.subledger.model.LegInput;
import io.kaleido.sdk.subledger.model.LockInput;
import io.kaleido.sdk.subledger.model.LockReleaseInput;
import io.kaleido.sdk.subledger.model.PartyIdentifierInput;
import io.kaleido.sdk.subledger.model.PartyInput;
import io.kaleido.sdk.subledger.model.SignalInput;
import io.kaleido.sdk.subledger.model.StateArchivalInput;
import io.kaleido.sdk.subledger.model.StateInput;
import io.kaleido.sdk.subledger.model.StepInput;
import io.kaleido.sdk.subledger.model.StepOutcomeInput;
import io.kaleido.sdk.subledger.model.StepStartInput;
import io.kaleido.sdk.subledger.model.TokenInput;
import io.kaleido.sdk.subledger.model.TransactionInput;
import io.kaleido.sdk.subledger.model.TransactionOutcomeInput;
import io.kaleido.sdk.subledger.model.TransactionTypeInput;
import io.kaleido.sdk.subledger.model.TransferInput;
import io.kaleido.sdk.subledger.model.WalletAssignmentInput;
import io.kaleido.sdk.subledger.model.WalletIdentifierInput;
import io.kaleido.sdk.subledger.model.WalletInput;
import io.kaleido.sdk.subledger.model.WalletUnassignmentInput;

import java.util.List;

/**
 * A method for each section a bulk upsert can write, to add one item to it.
 *
 * @param <T> the type the methods return, for chaining
 */
public interface SectionAdders<T> {

    /**
     * Adds items to a section.
     *
     * @param root           the root of a scoped section, as a ref or a full URN; null for the others
     * @param updateStrategy the update strategy of these items, for a scoped section; null for the
     *                       section's own
     * @param duplicates     what to do with an item for a row already held
     */
    <I> T add(Section<I, ?> section, String root, List<? extends I> items, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates);

    /** Adds an item to {@code accounting.accounts} under a book, merging it into one already held for the same row. */
    default T addAccountingAccount(String bookUrn, AccountInput item) {
        return add(Section.ACCOUNTING_ACCOUNTS, bookUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code accounting.accounts} under a book. */
    default T addAccountingAccount(String bookUrn, AccountInput item, DuplicateStrategy duplicates) {
        return add(Section.ACCOUNTING_ACCOUNTS, bookUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code accounting.accounts} under a book, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addAccountingAccount(String bookUrn, AccountInput item, UpdateStrategy updateStrategy) {
        return add(Section.ACCOUNTING_ACCOUNTS, bookUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code accounting.accounts} under a book, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addAccountingAccount(String bookUrn, AccountInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.ACCOUNTING_ACCOUNTS, bookUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code accounting.books}, merging it into one already held for the same row. */
    default T addAccountingBook(BookInput item) {
        return add(Section.ACCOUNTING_BOOKS, null, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code accounting.books}. */
    default T addAccountingBook(BookInput item, DuplicateStrategy duplicates) {
        return add(Section.ACCOUNTING_BOOKS, null, List.of(item), null, duplicates);
    }

    /** Adds an item to {@code accounting.holdReleases} under a book, merging it into one already held for the same row. */
    default T addAccountingHoldRelease(String bookUrn, HoldReleaseInput item) {
        return add(Section.ACCOUNTING_HOLD_RELEASES, bookUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code accounting.holdReleases} under a book. */
    default T addAccountingHoldRelease(String bookUrn, HoldReleaseInput item, DuplicateStrategy duplicates) {
        return add(Section.ACCOUNTING_HOLD_RELEASES, bookUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code accounting.holdReleases} under a book, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addAccountingHoldRelease(String bookUrn, HoldReleaseInput item, UpdateStrategy updateStrategy) {
        return add(Section.ACCOUNTING_HOLD_RELEASES, bookUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code accounting.holdReleases} under a book, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addAccountingHoldRelease(String bookUrn, HoldReleaseInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.ACCOUNTING_HOLD_RELEASES, bookUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code accounting.holds} under a book, merging it into one already held for the same row. */
    default T addAccountingHold(String bookUrn, HoldInput item) {
        return add(Section.ACCOUNTING_HOLDS, bookUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code accounting.holds} under a book. */
    default T addAccountingHold(String bookUrn, HoldInput item, DuplicateStrategy duplicates) {
        return add(Section.ACCOUNTING_HOLDS, bookUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code accounting.holds} under a book, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addAccountingHold(String bookUrn, HoldInput item, UpdateStrategy updateStrategy) {
        return add(Section.ACCOUNTING_HOLDS, bookUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code accounting.holds} under a book, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addAccountingHold(String bookUrn, HoldInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.ACCOUNTING_HOLDS, bookUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code accounting.journalEntries} under a book, merging it into one already held for the same row. */
    default T addAccountingJournalEntry(String bookUrn, JournalEntryInput item) {
        return add(Section.ACCOUNTING_JOURNAL_ENTRIES, bookUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code accounting.journalEntries} under a book. */
    default T addAccountingJournalEntry(String bookUrn, JournalEntryInput item, DuplicateStrategy duplicates) {
        return add(Section.ACCOUNTING_JOURNAL_ENTRIES, bookUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code accounting.journalEntries} under a book, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addAccountingJournalEntry(String bookUrn, JournalEntryInput item, UpdateStrategy updateStrategy) {
        return add(Section.ACCOUNTING_JOURNAL_ENTRIES, bookUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code accounting.journalEntries} under a book, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addAccountingJournalEntry(String bookUrn, JournalEntryInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.ACCOUNTING_JOURNAL_ENTRIES, bookUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code accounting.walletAssignments} under a book, merging it into one already held for the same row. */
    default T addAccountingWalletAssignment(String bookUrn, WalletAssignmentInput item) {
        return add(Section.ACCOUNTING_WALLET_ASSIGNMENTS, bookUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code accounting.walletAssignments} under a book. */
    default T addAccountingWalletAssignment(String bookUrn, WalletAssignmentInput item, DuplicateStrategy duplicates) {
        return add(Section.ACCOUNTING_WALLET_ASSIGNMENTS, bookUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code accounting.walletAssignments} under a book, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addAccountingWalletAssignment(String bookUrn, WalletAssignmentInput item, UpdateStrategy updateStrategy) {
        return add(Section.ACCOUNTING_WALLET_ASSIGNMENTS, bookUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code accounting.walletAssignments} under a book, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addAccountingWalletAssignment(String bookUrn, WalletAssignmentInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.ACCOUNTING_WALLET_ASSIGNMENTS, bookUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code accounting.walletUnassignments} under a book, merging it into one already held for the same row. */
    default T addAccountingWalletUnassignment(String bookUrn, WalletUnassignmentInput item) {
        return add(Section.ACCOUNTING_WALLET_UNASSIGNMENTS, bookUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code accounting.walletUnassignments} under a book. */
    default T addAccountingWalletUnassignment(String bookUrn, WalletUnassignmentInput item, DuplicateStrategy duplicates) {
        return add(Section.ACCOUNTING_WALLET_UNASSIGNMENTS, bookUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code accounting.walletUnassignments} under a book, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addAccountingWalletUnassignment(String bookUrn, WalletUnassignmentInput item, UpdateStrategy updateStrategy) {
        return add(Section.ACCOUNTING_WALLET_UNASSIGNMENTS, bookUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code accounting.walletUnassignments} under a book, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addAccountingWalletUnassignment(String bookUrn, WalletUnassignmentInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.ACCOUNTING_WALLET_UNASSIGNMENTS, bookUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code blockchain.accounts} under a chain, merging it into one already held for the same row. */
    default T addBlockchainAccount(String chainUrn, ChainAccountInput item) {
        return add(Section.BLOCKCHAIN_ACCOUNTS, chainUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code blockchain.accounts} under a chain. */
    default T addBlockchainAccount(String chainUrn, ChainAccountInput item, DuplicateStrategy duplicates) {
        return add(Section.BLOCKCHAIN_ACCOUNTS, chainUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code blockchain.accounts} under a chain, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addBlockchainAccount(String chainUrn, ChainAccountInput item, UpdateStrategy updateStrategy) {
        return add(Section.BLOCKCHAIN_ACCOUNTS, chainUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code blockchain.accounts} under a chain, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addBlockchainAccount(String chainUrn, ChainAccountInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.BLOCKCHAIN_ACCOUNTS, chainUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code blockchain.blocks} under a chain, merging it into one already held for the same row. */
    default T addBlockchainBlock(String chainUrn, BlockInput item) {
        return add(Section.BLOCKCHAIN_BLOCKS, chainUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code blockchain.blocks} under a chain. */
    default T addBlockchainBlock(String chainUrn, BlockInput item, DuplicateStrategy duplicates) {
        return add(Section.BLOCKCHAIN_BLOCKS, chainUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code blockchain.blocks} under a chain, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addBlockchainBlock(String chainUrn, BlockInput item, UpdateStrategy updateStrategy) {
        return add(Section.BLOCKCHAIN_BLOCKS, chainUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code blockchain.blocks} under a chain, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addBlockchainBlock(String chainUrn, BlockInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.BLOCKCHAIN_BLOCKS, chainUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code blockchain.chains}, merging it into one already held for the same row. */
    default T addBlockchainChain(ChainInput item) {
        return add(Section.BLOCKCHAIN_CHAINS, null, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code blockchain.chains}. */
    default T addBlockchainChain(ChainInput item, DuplicateStrategy duplicates) {
        return add(Section.BLOCKCHAIN_CHAINS, null, List.of(item), null, duplicates);
    }

    /** Adds an item to {@code blockchain.deployments} under a chain, merging it into one already held for the same row. */
    default T addBlockchainDeployment(String chainUrn, DeploymentInput item) {
        return add(Section.BLOCKCHAIN_DEPLOYMENTS, chainUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code blockchain.deployments} under a chain. */
    default T addBlockchainDeployment(String chainUrn, DeploymentInput item, DuplicateStrategy duplicates) {
        return add(Section.BLOCKCHAIN_DEPLOYMENTS, chainUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code blockchain.deployments} under a chain, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addBlockchainDeployment(String chainUrn, DeploymentInput item, UpdateStrategy updateStrategy) {
        return add(Section.BLOCKCHAIN_DEPLOYMENTS, chainUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code blockchain.deployments} under a chain, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addBlockchainDeployment(String chainUrn, DeploymentInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.BLOCKCHAIN_DEPLOYMENTS, chainUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code blockchain.events} under a chain, merging it into one already held for the same row. */
    default T addBlockchainEvent(String chainUrn, ChainEventInput item) {
        return add(Section.BLOCKCHAIN_EVENTS, chainUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code blockchain.events} under a chain. */
    default T addBlockchainEvent(String chainUrn, ChainEventInput item, DuplicateStrategy duplicates) {
        return add(Section.BLOCKCHAIN_EVENTS, chainUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code blockchain.events} under a chain, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addBlockchainEvent(String chainUrn, ChainEventInput item, UpdateStrategy updateStrategy) {
        return add(Section.BLOCKCHAIN_EVENTS, chainUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code blockchain.events} under a chain, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addBlockchainEvent(String chainUrn, ChainEventInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.BLOCKCHAIN_EVENTS, chainUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code blockchain.stateArchivals} under a chain, merging it into one already held for the same row. */
    default T addBlockchainStateArchival(String chainUrn, StateArchivalInput item) {
        return add(Section.BLOCKCHAIN_STATE_ARCHIVALS, chainUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code blockchain.stateArchivals} under a chain. */
    default T addBlockchainStateArchival(String chainUrn, StateArchivalInput item, DuplicateStrategy duplicates) {
        return add(Section.BLOCKCHAIN_STATE_ARCHIVALS, chainUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code blockchain.stateArchivals} under a chain, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addBlockchainStateArchival(String chainUrn, StateArchivalInput item, UpdateStrategy updateStrategy) {
        return add(Section.BLOCKCHAIN_STATE_ARCHIVALS, chainUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code blockchain.stateArchivals} under a chain, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addBlockchainStateArchival(String chainUrn, StateArchivalInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.BLOCKCHAIN_STATE_ARCHIVALS, chainUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code blockchain.states} under a chain, merging it into one already held for the same row. */
    default T addBlockchainState(String chainUrn, StateInput item) {
        return add(Section.BLOCKCHAIN_STATES, chainUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code blockchain.states} under a chain. */
    default T addBlockchainState(String chainUrn, StateInput item, DuplicateStrategy duplicates) {
        return add(Section.BLOCKCHAIN_STATES, chainUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code blockchain.states} under a chain, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addBlockchainState(String chainUrn, StateInput item, UpdateStrategy updateStrategy) {
        return add(Section.BLOCKCHAIN_STATES, chainUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code blockchain.states} under a chain, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addBlockchainState(String chainUrn, StateInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.BLOCKCHAIN_STATES, chainUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code blockchain.transactions} under a chain, merging it into one already held for the same row. */
    default T addBlockchainTransaction(String chainUrn, ChainTransactionInput item) {
        return add(Section.BLOCKCHAIN_TRANSACTIONS, chainUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code blockchain.transactions} under a chain. */
    default T addBlockchainTransaction(String chainUrn, ChainTransactionInput item, DuplicateStrategy duplicates) {
        return add(Section.BLOCKCHAIN_TRANSACTIONS, chainUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code blockchain.transactions} under a chain, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addBlockchainTransaction(String chainUrn, ChainTransactionInput item, UpdateStrategy updateStrategy) {
        return add(Section.BLOCKCHAIN_TRANSACTIONS, chainUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code blockchain.transactions} under a chain, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addBlockchainTransaction(String chainUrn, ChainTransactionInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.BLOCKCHAIN_TRANSACTIONS, chainUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code lifecycle.conditions} under a transaction type, merging it into one already held for the same row. */
    default T addLifecycleCondition(String transactionTypeUrn, ConditionInput item) {
        return add(Section.LIFECYCLE_CONDITIONS, transactionTypeUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code lifecycle.conditions} under a transaction type. */
    default T addLifecycleCondition(String transactionTypeUrn, ConditionInput item, DuplicateStrategy duplicates) {
        return add(Section.LIFECYCLE_CONDITIONS, transactionTypeUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code lifecycle.conditions} under a transaction type, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addLifecycleCondition(String transactionTypeUrn, ConditionInput item, UpdateStrategy updateStrategy) {
        return add(Section.LIFECYCLE_CONDITIONS, transactionTypeUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code lifecycle.conditions} under a transaction type, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addLifecycleCondition(String transactionTypeUrn, ConditionInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.LIFECYCLE_CONDITIONS, transactionTypeUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code lifecycle.legs} under a transaction type, merging it into one already held for the same row. */
    default T addLifecycleLeg(String transactionTypeUrn, LegInput item) {
        return add(Section.LIFECYCLE_LEGS, transactionTypeUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code lifecycle.legs} under a transaction type. */
    default T addLifecycleLeg(String transactionTypeUrn, LegInput item, DuplicateStrategy duplicates) {
        return add(Section.LIFECYCLE_LEGS, transactionTypeUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code lifecycle.legs} under a transaction type, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addLifecycleLeg(String transactionTypeUrn, LegInput item, UpdateStrategy updateStrategy) {
        return add(Section.LIFECYCLE_LEGS, transactionTypeUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code lifecycle.legs} under a transaction type, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addLifecycleLeg(String transactionTypeUrn, LegInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.LIFECYCLE_LEGS, transactionTypeUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code lifecycle.signals}, merging it into one already held for the same row. */
    default T addLifecycleSignal(SignalInput item) {
        return add(Section.LIFECYCLE_SIGNALS, null, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code lifecycle.signals}. */
    default T addLifecycleSignal(SignalInput item, DuplicateStrategy duplicates) {
        return add(Section.LIFECYCLE_SIGNALS, null, List.of(item), null, duplicates);
    }

    /** Adds an item to {@code lifecycle.stepOutcomes} under a transaction type, merging it into one already held for the same row. */
    default T addLifecycleStepOutcome(String transactionTypeUrn, StepOutcomeInput item) {
        return add(Section.LIFECYCLE_STEP_OUTCOMES, transactionTypeUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code lifecycle.stepOutcomes} under a transaction type. */
    default T addLifecycleStepOutcome(String transactionTypeUrn, StepOutcomeInput item, DuplicateStrategy duplicates) {
        return add(Section.LIFECYCLE_STEP_OUTCOMES, transactionTypeUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code lifecycle.stepOutcomes} under a transaction type, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addLifecycleStepOutcome(String transactionTypeUrn, StepOutcomeInput item, UpdateStrategy updateStrategy) {
        return add(Section.LIFECYCLE_STEP_OUTCOMES, transactionTypeUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code lifecycle.stepOutcomes} under a transaction type, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addLifecycleStepOutcome(String transactionTypeUrn, StepOutcomeInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.LIFECYCLE_STEP_OUTCOMES, transactionTypeUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code lifecycle.stepStarts} under a transaction type, merging it into one already held for the same row. */
    default T addLifecycleStepStart(String transactionTypeUrn, StepStartInput item) {
        return add(Section.LIFECYCLE_STEP_STARTS, transactionTypeUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code lifecycle.stepStarts} under a transaction type. */
    default T addLifecycleStepStart(String transactionTypeUrn, StepStartInput item, DuplicateStrategy duplicates) {
        return add(Section.LIFECYCLE_STEP_STARTS, transactionTypeUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code lifecycle.stepStarts} under a transaction type, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addLifecycleStepStart(String transactionTypeUrn, StepStartInput item, UpdateStrategy updateStrategy) {
        return add(Section.LIFECYCLE_STEP_STARTS, transactionTypeUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code lifecycle.stepStarts} under a transaction type, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addLifecycleStepStart(String transactionTypeUrn, StepStartInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.LIFECYCLE_STEP_STARTS, transactionTypeUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code lifecycle.steps} under a transaction type, merging it into one already held for the same row. */
    default T addLifecycleStep(String transactionTypeUrn, StepInput item) {
        return add(Section.LIFECYCLE_STEPS, transactionTypeUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code lifecycle.steps} under a transaction type. */
    default T addLifecycleStep(String transactionTypeUrn, StepInput item, DuplicateStrategy duplicates) {
        return add(Section.LIFECYCLE_STEPS, transactionTypeUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code lifecycle.steps} under a transaction type, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addLifecycleStep(String transactionTypeUrn, StepInput item, UpdateStrategy updateStrategy) {
        return add(Section.LIFECYCLE_STEPS, transactionTypeUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code lifecycle.steps} under a transaction type, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addLifecycleStep(String transactionTypeUrn, StepInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.LIFECYCLE_STEPS, transactionTypeUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code lifecycle.transactionOutcomes} under a transaction type, merging it into one already held for the same row. */
    default T addLifecycleTransactionOutcome(String transactionTypeUrn, TransactionOutcomeInput item) {
        return add(Section.LIFECYCLE_TRANSACTION_OUTCOMES, transactionTypeUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code lifecycle.transactionOutcomes} under a transaction type. */
    default T addLifecycleTransactionOutcome(String transactionTypeUrn, TransactionOutcomeInput item, DuplicateStrategy duplicates) {
        return add(Section.LIFECYCLE_TRANSACTION_OUTCOMES, transactionTypeUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code lifecycle.transactionOutcomes} under a transaction type, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addLifecycleTransactionOutcome(String transactionTypeUrn, TransactionOutcomeInput item, UpdateStrategy updateStrategy) {
        return add(Section.LIFECYCLE_TRANSACTION_OUTCOMES, transactionTypeUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code lifecycle.transactionOutcomes} under a transaction type, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addLifecycleTransactionOutcome(String transactionTypeUrn, TransactionOutcomeInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.LIFECYCLE_TRANSACTION_OUTCOMES, transactionTypeUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code lifecycle.transactionTypes}, merging it into one already held for the same row. */
    default T addLifecycleTransactionType(TransactionTypeInput item) {
        return add(Section.LIFECYCLE_TRANSACTION_TYPES, null, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code lifecycle.transactionTypes}. */
    default T addLifecycleTransactionType(TransactionTypeInput item, DuplicateStrategy duplicates) {
        return add(Section.LIFECYCLE_TRANSACTION_TYPES, null, List.of(item), null, duplicates);
    }

    /** Adds an item to {@code lifecycle.transactions} under a transaction type, merging it into one already held for the same row. */
    default T addLifecycleTransaction(String transactionTypeUrn, TransactionInput item) {
        return add(Section.LIFECYCLE_TRANSACTIONS, transactionTypeUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code lifecycle.transactions} under a transaction type. */
    default T addLifecycleTransaction(String transactionTypeUrn, TransactionInput item, DuplicateStrategy duplicates) {
        return add(Section.LIFECYCLE_TRANSACTIONS, transactionTypeUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code lifecycle.transactions} under a transaction type, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addLifecycleTransaction(String transactionTypeUrn, TransactionInput item, UpdateStrategy updateStrategy) {
        return add(Section.LIFECYCLE_TRANSACTIONS, transactionTypeUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code lifecycle.transactions} under a transaction type, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addLifecycleTransaction(String transactionTypeUrn, TransactionInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.LIFECYCLE_TRANSACTIONS, transactionTypeUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code registry.assetIdentifiers}, merging it into one already held for the same row. */
    default T addRegistryAssetIdentifier(AssetIdentifierInput item) {
        return add(Section.REGISTRY_ASSET_IDENTIFIERS, null, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code registry.assetIdentifiers}. */
    default T addRegistryAssetIdentifier(AssetIdentifierInput item, DuplicateStrategy duplicates) {
        return add(Section.REGISTRY_ASSET_IDENTIFIERS, null, List.of(item), null, duplicates);
    }

    /** Adds an item to {@code registry.assets}, merging it into one already held for the same row. */
    default T addRegistryAsset(AssetInput item) {
        return add(Section.REGISTRY_ASSETS, null, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code registry.assets}. */
    default T addRegistryAsset(AssetInput item, DuplicateStrategy duplicates) {
        return add(Section.REGISTRY_ASSETS, null, List.of(item), null, duplicates);
    }

    /** Adds an item to {@code registry.contractIdentifiers}, merging it into one already held for the same row. */
    default T addRegistryContractIdentifier(ContractIdentifierInput item) {
        return add(Section.REGISTRY_CONTRACT_IDENTIFIERS, null, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code registry.contractIdentifiers}. */
    default T addRegistryContractIdentifier(ContractIdentifierInput item, DuplicateStrategy duplicates) {
        return add(Section.REGISTRY_CONTRACT_IDENTIFIERS, null, List.of(item), null, duplicates);
    }

    /** Adds an item to {@code registry.contracts}, merging it into one already held for the same row. */
    default T addRegistryContract(ContractInput item) {
        return add(Section.REGISTRY_CONTRACTS, null, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code registry.contracts}. */
    default T addRegistryContract(ContractInput item, DuplicateStrategy duplicates) {
        return add(Section.REGISTRY_CONTRACTS, null, List.of(item), null, duplicates);
    }

    /** Adds an item to {@code registry.parties}, merging it into one already held for the same row. */
    default T addRegistryParty(PartyInput item) {
        return add(Section.REGISTRY_PARTIES, null, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code registry.parties}. */
    default T addRegistryParty(PartyInput item, DuplicateStrategy duplicates) {
        return add(Section.REGISTRY_PARTIES, null, List.of(item), null, duplicates);
    }

    /** Adds an item to {@code registry.partyIdentifiers}, merging it into one already held for the same row. */
    default T addRegistryPartyIdentifier(PartyIdentifierInput item) {
        return add(Section.REGISTRY_PARTY_IDENTIFIERS, null, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code registry.partyIdentifiers}. */
    default T addRegistryPartyIdentifier(PartyIdentifierInput item, DuplicateStrategy duplicates) {
        return add(Section.REGISTRY_PARTY_IDENTIFIERS, null, List.of(item), null, duplicates);
    }

    /** Adds an item to {@code registry.walletIdentifiers}, merging it into one already held for the same row. */
    default T addRegistryWalletIdentifier(WalletIdentifierInput item) {
        return add(Section.REGISTRY_WALLET_IDENTIFIERS, null, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code registry.walletIdentifiers}. */
    default T addRegistryWalletIdentifier(WalletIdentifierInput item, DuplicateStrategy duplicates) {
        return add(Section.REGISTRY_WALLET_IDENTIFIERS, null, List.of(item), null, duplicates);
    }

    /** Adds an item to {@code registry.wallets}, merging it into one already held for the same row. */
    default T addRegistryWallet(WalletInput item) {
        return add(Section.REGISTRY_WALLETS, null, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code registry.wallets}. */
    default T addRegistryWallet(WalletInput item, DuplicateStrategy duplicates) {
        return add(Section.REGISTRY_WALLETS, null, List.of(item), null, duplicates);
    }

    /** Adds an item to {@code token.coinSpends} under a token, merging it into one already held for the same row. */
    default T addTokenCoinSpend(String tokenUrn, CoinSpendInput item) {
        return add(Section.TOKEN_COIN_SPENDS, tokenUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code token.coinSpends} under a token. */
    default T addTokenCoinSpend(String tokenUrn, CoinSpendInput item, DuplicateStrategy duplicates) {
        return add(Section.TOKEN_COIN_SPENDS, tokenUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code token.coinSpends} under a token, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addTokenCoinSpend(String tokenUrn, CoinSpendInput item, UpdateStrategy updateStrategy) {
        return add(Section.TOKEN_COIN_SPENDS, tokenUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code token.coinSpends} under a token, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addTokenCoinSpend(String tokenUrn, CoinSpendInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.TOKEN_COIN_SPENDS, tokenUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code token.coins} under a token, merging it into one already held for the same row. */
    default T addTokenCoin(String tokenUrn, CoinInput item) {
        return add(Section.TOKEN_COINS, tokenUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code token.coins} under a token. */
    default T addTokenCoin(String tokenUrn, CoinInput item, DuplicateStrategy duplicates) {
        return add(Section.TOKEN_COINS, tokenUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code token.coins} under a token, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addTokenCoin(String tokenUrn, CoinInput item, UpdateStrategy updateStrategy) {
        return add(Section.TOKEN_COINS, tokenUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code token.coins} under a token, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addTokenCoin(String tokenUrn, CoinInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.TOKEN_COINS, tokenUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code token.lockReleases} under a token, merging it into one already held for the same row. */
    default T addTokenLockRelease(String tokenUrn, LockReleaseInput item) {
        return add(Section.TOKEN_LOCK_RELEASES, tokenUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code token.lockReleases} under a token. */
    default T addTokenLockRelease(String tokenUrn, LockReleaseInput item, DuplicateStrategy duplicates) {
        return add(Section.TOKEN_LOCK_RELEASES, tokenUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code token.lockReleases} under a token, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addTokenLockRelease(String tokenUrn, LockReleaseInput item, UpdateStrategy updateStrategy) {
        return add(Section.TOKEN_LOCK_RELEASES, tokenUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code token.lockReleases} under a token, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addTokenLockRelease(String tokenUrn, LockReleaseInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.TOKEN_LOCK_RELEASES, tokenUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code token.locks} under a token, merging it into one already held for the same row. */
    default T addTokenLock(String tokenUrn, LockInput item) {
        return add(Section.TOKEN_LOCKS, tokenUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code token.locks} under a token. */
    default T addTokenLock(String tokenUrn, LockInput item, DuplicateStrategy duplicates) {
        return add(Section.TOKEN_LOCKS, tokenUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code token.locks} under a token, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addTokenLock(String tokenUrn, LockInput item, UpdateStrategy updateStrategy) {
        return add(Section.TOKEN_LOCKS, tokenUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code token.locks} under a token, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addTokenLock(String tokenUrn, LockInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.TOKEN_LOCKS, tokenUrn, List.of(item), updateStrategy, duplicates);
    }

    /** Adds an item to {@code token.tokens}, merging it into one already held for the same row. */
    default T addTokenToken(TokenInput item) {
        return add(Section.TOKEN_TOKENS, null, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code token.tokens}. */
    default T addTokenToken(TokenInput item, DuplicateStrategy duplicates) {
        return add(Section.TOKEN_TOKENS, null, List.of(item), null, duplicates);
    }

    /** Adds an item to {@code token.transfers} under a token, merging it into one already held for the same row. */
    default T addTokenTransfer(String tokenUrn, TransferInput item) {
        return add(Section.TOKEN_TRANSFERS, tokenUrn, List.of(item), null, DuplicateStrategy.MERGE);
    }

    /** Adds an item to {@code token.transfers} under a token. */
    default T addTokenTransfer(String tokenUrn, TransferInput item, DuplicateStrategy duplicates) {
        return add(Section.TOKEN_TRANSFERS, tokenUrn, List.of(item), null, duplicates);
    }

    /**
     * Adds an item to {@code token.transfers} under a token, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addTokenTransfer(String tokenUrn, TransferInput item, UpdateStrategy updateStrategy) {
        return add(Section.TOKEN_TRANSFERS, tokenUrn, List.of(item), updateStrategy, DuplicateStrategy.MERGE);
    }

    /**
     * Adds an item to {@code token.transfers} under a token, written with its own update
     * strategy; items added without one keep the section's.
     *
     * @throws IllegalArgumentException when the row is already held with another strategy
     */
    default T addTokenTransfer(String tokenUrn, TransferInput item, UpdateStrategy updateStrategy,
            DuplicateStrategy duplicates) {
        return add(Section.TOKEN_TRANSFERS, tokenUrn, List.of(item), updateStrategy, duplicates);
    }
}
