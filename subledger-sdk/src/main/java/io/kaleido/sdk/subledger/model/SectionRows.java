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

package io.kaleido.sdk.subledger.model;

import io.kaleido.sdk.subledger.Section;

import java.util.List;

/** The rows a bulk upsert returned, by section; empty unless the section asked for rows. */
public interface SectionRows {

    /** The rows of a section. */
    <O> List<O> rows(Section<?, O> section);

    /** The rows of {@code accounting.accounts}. */
    default List<Account> accountingAccounts() {
        return rows(Section.ACCOUNTING_ACCOUNTS);
    }

    /** The rows of {@code accounting.books}. */
    default List<Book> accountingBooks() {
        return rows(Section.ACCOUNTING_BOOKS);
    }

    /** The rows of {@code accounting.holdReleases}. */
    default List<HoldRelease> accountingHoldReleases() {
        return rows(Section.ACCOUNTING_HOLD_RELEASES);
    }

    /** The rows of {@code accounting.holds}. */
    default List<Hold> accountingHolds() {
        return rows(Section.ACCOUNTING_HOLDS);
    }

    /** The rows of {@code accounting.journalEntries}. */
    default List<JournalEntry> accountingJournalEntries() {
        return rows(Section.ACCOUNTING_JOURNAL_ENTRIES);
    }

    /** The rows of {@code accounting.walletAssignments}. */
    default List<WalletAssignment> accountingWalletAssignments() {
        return rows(Section.ACCOUNTING_WALLET_ASSIGNMENTS);
    }

    /** The rows of {@code accounting.walletUnassignments}. */
    default List<WalletUnassignment> accountingWalletUnassignments() {
        return rows(Section.ACCOUNTING_WALLET_UNASSIGNMENTS);
    }

    /** The rows of {@code blockchain.accounts}. */
    default List<ChainAccount> blockchainAccounts() {
        return rows(Section.BLOCKCHAIN_ACCOUNTS);
    }

    /** The rows of {@code blockchain.blocks}. */
    default List<Block> blockchainBlocks() {
        return rows(Section.BLOCKCHAIN_BLOCKS);
    }

    /** The rows of {@code blockchain.chains}. */
    default List<Chain> blockchainChains() {
        return rows(Section.BLOCKCHAIN_CHAINS);
    }

    /** The rows of {@code blockchain.deployments}. */
    default List<Deployment> blockchainDeployments() {
        return rows(Section.BLOCKCHAIN_DEPLOYMENTS);
    }

    /** The rows of {@code blockchain.events}. */
    default List<ChainEvent> blockchainEvents() {
        return rows(Section.BLOCKCHAIN_EVENTS);
    }

    /** The rows of {@code blockchain.stateArchivals}. */
    default List<StateArchival> blockchainStateArchivals() {
        return rows(Section.BLOCKCHAIN_STATE_ARCHIVALS);
    }

    /** The rows of {@code blockchain.states}. */
    default List<State> blockchainStates() {
        return rows(Section.BLOCKCHAIN_STATES);
    }

    /** The rows of {@code blockchain.transactions}. */
    default List<ChainTransaction> blockchainTransactions() {
        return rows(Section.BLOCKCHAIN_TRANSACTIONS);
    }

    /** The rows of {@code lifecycle.conditions}. */
    default List<Condition> lifecycleConditions() {
        return rows(Section.LIFECYCLE_CONDITIONS);
    }

    /** The rows of {@code lifecycle.legs}. */
    default List<Leg> lifecycleLegs() {
        return rows(Section.LIFECYCLE_LEGS);
    }

    /** The rows of {@code lifecycle.signals}. */
    default List<Signal> lifecycleSignals() {
        return rows(Section.LIFECYCLE_SIGNALS);
    }

    /** The rows of {@code lifecycle.stepOutcomes}. */
    default List<StepOutcome> lifecycleStepOutcomes() {
        return rows(Section.LIFECYCLE_STEP_OUTCOMES);
    }

    /** The rows of {@code lifecycle.stepStarts}. */
    default List<StepStart> lifecycleStepStarts() {
        return rows(Section.LIFECYCLE_STEP_STARTS);
    }

    /** The rows of {@code lifecycle.steps}. */
    default List<Step> lifecycleSteps() {
        return rows(Section.LIFECYCLE_STEPS);
    }

    /** The rows of {@code lifecycle.transactionOutcomes}. */
    default List<TransactionOutcome> lifecycleTransactionOutcomes() {
        return rows(Section.LIFECYCLE_TRANSACTION_OUTCOMES);
    }

    /** The rows of {@code lifecycle.transactionTypes}. */
    default List<TransactionType> lifecycleTransactionTypes() {
        return rows(Section.LIFECYCLE_TRANSACTION_TYPES);
    }

    /** The rows of {@code lifecycle.transactions}. */
    default List<Transaction> lifecycleTransactions() {
        return rows(Section.LIFECYCLE_TRANSACTIONS);
    }

    /** The rows of {@code registry.assetIdentifiers}. */
    default List<AssetIdentifier> registryAssetIdentifiers() {
        return rows(Section.REGISTRY_ASSET_IDENTIFIERS);
    }

    /** The rows of {@code registry.assets}. */
    default List<Asset> registryAssets() {
        return rows(Section.REGISTRY_ASSETS);
    }

    /** The rows of {@code registry.contractIdentifiers}. */
    default List<ContractIdentifier> registryContractIdentifiers() {
        return rows(Section.REGISTRY_CONTRACT_IDENTIFIERS);
    }

    /** The rows of {@code registry.contracts}. */
    default List<Contract> registryContracts() {
        return rows(Section.REGISTRY_CONTRACTS);
    }

    /** The rows of {@code registry.parties}. */
    default List<Party> registryParties() {
        return rows(Section.REGISTRY_PARTIES);
    }

    /** The rows of {@code registry.partyIdentifiers}. */
    default List<PartyIdentifier> registryPartyIdentifiers() {
        return rows(Section.REGISTRY_PARTY_IDENTIFIERS);
    }

    /** The rows of {@code registry.walletIdentifiers}. */
    default List<WalletIdentifier> registryWalletIdentifiers() {
        return rows(Section.REGISTRY_WALLET_IDENTIFIERS);
    }

    /** The rows of {@code registry.wallets}. */
    default List<Wallet> registryWallets() {
        return rows(Section.REGISTRY_WALLETS);
    }

    /** The rows of {@code token.coinSpends}. */
    default List<CoinSpend> tokenCoinSpends() {
        return rows(Section.TOKEN_COIN_SPENDS);
    }

    /** The rows of {@code token.coins}. */
    default List<Coin> tokenCoins() {
        return rows(Section.TOKEN_COINS);
    }

    /** The rows of {@code token.lockReleases}. */
    default List<LockRelease> tokenLockReleases() {
        return rows(Section.TOKEN_LOCK_RELEASES);
    }

    /** The rows of {@code token.locks}. */
    default List<Lock> tokenLocks() {
        return rows(Section.TOKEN_LOCKS);
    }

    /** The rows of {@code token.tokens}. */
    default List<Token> tokenTokens() {
        return rows(Section.TOKEN_TOKENS);
    }

    /** The rows of {@code token.transfers}. */
    default List<Transfer> tokenTransfers() {
        return rows(Section.TOKEN_TRANSFERS);
    }
}
