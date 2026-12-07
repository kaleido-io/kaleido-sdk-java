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

/** The items a bulk query matched, by section; those of every page of the section together. */
public interface SectionItems {

    /** The items of a section. */
    <O> List<O> items(Section<?, O> section);

    /** The items of {@code accounting.accounts}. */
    default List<Account> accountingAccounts() {
        return items(Section.ACCOUNTING_ACCOUNTS);
    }

    /** The items of {@code accounting.books}. */
    default List<Book> accountingBooks() {
        return items(Section.ACCOUNTING_BOOKS);
    }

    /** The items of {@code accounting.holdReleases}. */
    default List<HoldRelease> accountingHoldReleases() {
        return items(Section.ACCOUNTING_HOLD_RELEASES);
    }

    /** The items of {@code accounting.holds}. */
    default List<Hold> accountingHolds() {
        return items(Section.ACCOUNTING_HOLDS);
    }

    /** The items of {@code accounting.journalEntries}. */
    default List<JournalEntry> accountingJournalEntries() {
        return items(Section.ACCOUNTING_JOURNAL_ENTRIES);
    }

    /** The items of {@code accounting.positions}. */
    default List<Position> accountingPositions() {
        return items(Section.ACCOUNTING_POSITIONS);
    }

    /** The items of {@code accounting.postings}. */
    default List<Posting> accountingPostings() {
        return items(Section.ACCOUNTING_POSTINGS);
    }

    /** The items of {@code accounting.walletAssignments}. */
    default List<WalletAssignment> accountingWalletAssignments() {
        return items(Section.ACCOUNTING_WALLET_ASSIGNMENTS);
    }

    /** The items of {@code accounting.walletUnassignments}. */
    default List<WalletUnassignment> accountingWalletUnassignments() {
        return items(Section.ACCOUNTING_WALLET_UNASSIGNMENTS);
    }

    /** The items of {@code blockchain.accounts}. */
    default List<ChainAccount> blockchainAccounts() {
        return items(Section.BLOCKCHAIN_ACCOUNTS);
    }

    /** The items of {@code blockchain.blocks}. */
    default List<Block> blockchainBlocks() {
        return items(Section.BLOCKCHAIN_BLOCKS);
    }

    /** The items of {@code blockchain.chains}. */
    default List<Chain> blockchainChains() {
        return items(Section.BLOCKCHAIN_CHAINS);
    }

    /** The items of {@code blockchain.deployments}. */
    default List<Deployment> blockchainDeployments() {
        return items(Section.BLOCKCHAIN_DEPLOYMENTS);
    }

    /** The items of {@code blockchain.events}. */
    default List<ChainEvent> blockchainEvents() {
        return items(Section.BLOCKCHAIN_EVENTS);
    }

    /** The items of {@code blockchain.stateArchivals}. */
    default List<StateArchival> blockchainStateArchivals() {
        return items(Section.BLOCKCHAIN_STATE_ARCHIVALS);
    }

    /** The items of {@code blockchain.states}. */
    default List<State> blockchainStates() {
        return items(Section.BLOCKCHAIN_STATES);
    }

    /** The items of {@code blockchain.transactions}. */
    default List<ChainTransaction> blockchainTransactions() {
        return items(Section.BLOCKCHAIN_TRANSACTIONS);
    }

    /** The items of {@code lifecycle.conditions}. */
    default List<Condition> lifecycleConditions() {
        return items(Section.LIFECYCLE_CONDITIONS);
    }

    /** The items of {@code lifecycle.events}. */
    default List<Event> lifecycleEvents() {
        return items(Section.LIFECYCLE_EVENTS);
    }

    /** The items of {@code lifecycle.legs}. */
    default List<Leg> lifecycleLegs() {
        return items(Section.LIFECYCLE_LEGS);
    }

    /** The items of {@code lifecycle.signals}. */
    default List<Signal> lifecycleSignals() {
        return items(Section.LIFECYCLE_SIGNALS);
    }

    /** The items of {@code lifecycle.stepOutcomes}. */
    default List<StepOutcome> lifecycleStepOutcomes() {
        return items(Section.LIFECYCLE_STEP_OUTCOMES);
    }

    /** The items of {@code lifecycle.stepStarts}. */
    default List<StepStart> lifecycleStepStarts() {
        return items(Section.LIFECYCLE_STEP_STARTS);
    }

    /** The items of {@code lifecycle.steps}. */
    default List<Step> lifecycleSteps() {
        return items(Section.LIFECYCLE_STEPS);
    }

    /** The items of {@code lifecycle.transactionOutcomes}. */
    default List<TransactionOutcome> lifecycleTransactionOutcomes() {
        return items(Section.LIFECYCLE_TRANSACTION_OUTCOMES);
    }

    /** The items of {@code lifecycle.transactionTypes}. */
    default List<TransactionType> lifecycleTransactionTypes() {
        return items(Section.LIFECYCLE_TRANSACTION_TYPES);
    }

    /** The items of {@code lifecycle.transactions}. */
    default List<Transaction> lifecycleTransactions() {
        return items(Section.LIFECYCLE_TRANSACTIONS);
    }

    /** The items of {@code registry.assetIdentifiers}. */
    default List<AssetIdentifier> registryAssetIdentifiers() {
        return items(Section.REGISTRY_ASSET_IDENTIFIERS);
    }

    /** The items of {@code registry.assets}. */
    default List<Asset> registryAssets() {
        return items(Section.REGISTRY_ASSETS);
    }

    /** The items of {@code registry.contractIdentifiers}. */
    default List<ContractIdentifier> registryContractIdentifiers() {
        return items(Section.REGISTRY_CONTRACT_IDENTIFIERS);
    }

    /** The items of {@code registry.contracts}. */
    default List<Contract> registryContracts() {
        return items(Section.REGISTRY_CONTRACTS);
    }

    /** The items of {@code registry.parties}. */
    default List<Party> registryParties() {
        return items(Section.REGISTRY_PARTIES);
    }

    /** The items of {@code registry.partyIdentifiers}. */
    default List<PartyIdentifier> registryPartyIdentifiers() {
        return items(Section.REGISTRY_PARTY_IDENTIFIERS);
    }

    /** The items of {@code registry.walletIdentifiers}. */
    default List<WalletIdentifier> registryWalletIdentifiers() {
        return items(Section.REGISTRY_WALLET_IDENTIFIERS);
    }

    /** The items of {@code registry.wallets}. */
    default List<Wallet> registryWallets() {
        return items(Section.REGISTRY_WALLETS);
    }

    /** The items of {@code token.balanceChanges}. */
    default List<BalanceChange> tokenBalanceChanges() {
        return items(Section.TOKEN_BALANCE_CHANGES);
    }

    /** The items of {@code token.balances}. */
    default List<Balance> tokenBalances() {
        return items(Section.TOKEN_BALANCES);
    }

    /** The items of {@code token.coinSpends}. */
    default List<CoinSpend> tokenCoinSpends() {
        return items(Section.TOKEN_COIN_SPENDS);
    }

    /** The items of {@code token.coins}. */
    default List<Coin> tokenCoins() {
        return items(Section.TOKEN_COINS);
    }

    /** The items of {@code token.lockReleases}. */
    default List<LockRelease> tokenLockReleases() {
        return items(Section.TOKEN_LOCK_RELEASES);
    }

    /** The items of {@code token.locks}. */
    default List<Lock> tokenLocks() {
        return items(Section.TOKEN_LOCKS);
    }

    /** The items of {@code token.tokens}. */
    default List<Token> tokenTokens() {
        return items(Section.TOKEN_TOKENS);
    }

    /** The items of {@code token.transfers}. */
    default List<Transfer> tokenTransfers() {
        return items(Section.TOKEN_TRANSFERS);
    }
}
