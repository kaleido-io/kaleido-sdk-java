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

/**
 * A method for each section a bulk query can read.
 *
 * @param <T> the type the methods return, for chaining
 */
public interface SectionQueries<T> {

    /**
     * Queries a section.
     *
     * @param root the root of a scoped section, as a ref or a full URN; null for the others
     */
    T query(Section<?, ?> section, String root, Query query);

    /** Queries {@code accounting.accounts} under a book. */
    default T queryAccountingAccounts(String bookUrn, Query query) {
        return query(Section.ACCOUNTING_ACCOUNTS, bookUrn, query);
    }

    /** Queries {@code accounting.books}. */
    default T queryAccountingBooks(Query query) {
        return query(Section.ACCOUNTING_BOOKS, null, query);
    }

    /** Queries {@code accounting.holdReleases} under a book. */
    default T queryAccountingHoldReleases(String bookUrn, Query query) {
        return query(Section.ACCOUNTING_HOLD_RELEASES, bookUrn, query);
    }

    /** Queries {@code accounting.holds} under a book. */
    default T queryAccountingHolds(String bookUrn, Query query) {
        return query(Section.ACCOUNTING_HOLDS, bookUrn, query);
    }

    /** Queries {@code accounting.journalEntries} under a book. */
    default T queryAccountingJournalEntries(String bookUrn, Query query) {
        return query(Section.ACCOUNTING_JOURNAL_ENTRIES, bookUrn, query);
    }

    /** Queries {@code accounting.positions} under a book. */
    default T queryAccountingPositions(String bookUrn, Query query) {
        return query(Section.ACCOUNTING_POSITIONS, bookUrn, query);
    }

    /** Queries {@code accounting.postings} under a book. */
    default T queryAccountingPostings(String bookUrn, Query query) {
        return query(Section.ACCOUNTING_POSTINGS, bookUrn, query);
    }

    /** Queries {@code accounting.walletAssignments} under a book. */
    default T queryAccountingWalletAssignments(String bookUrn, Query query) {
        return query(Section.ACCOUNTING_WALLET_ASSIGNMENTS, bookUrn, query);
    }

    /** Queries {@code accounting.walletUnassignments} under a book. */
    default T queryAccountingWalletUnassignments(String bookUrn, Query query) {
        return query(Section.ACCOUNTING_WALLET_UNASSIGNMENTS, bookUrn, query);
    }

    /** Queries {@code blockchain.accounts} under a chain. */
    default T queryBlockchainAccounts(String chainUrn, Query query) {
        return query(Section.BLOCKCHAIN_ACCOUNTS, chainUrn, query);
    }

    /** Queries {@code blockchain.blocks} under a chain. */
    default T queryBlockchainBlocks(String chainUrn, Query query) {
        return query(Section.BLOCKCHAIN_BLOCKS, chainUrn, query);
    }

    /** Queries {@code blockchain.chains}. */
    default T queryBlockchainChains(Query query) {
        return query(Section.BLOCKCHAIN_CHAINS, null, query);
    }

    /** Queries {@code blockchain.deployments} under a chain. */
    default T queryBlockchainDeployments(String chainUrn, Query query) {
        return query(Section.BLOCKCHAIN_DEPLOYMENTS, chainUrn, query);
    }

    /** Queries {@code blockchain.events} under a chain. */
    default T queryBlockchainEvents(String chainUrn, Query query) {
        return query(Section.BLOCKCHAIN_EVENTS, chainUrn, query);
    }

    /** Queries {@code blockchain.stateArchivals} under a chain. */
    default T queryBlockchainStateArchivals(String chainUrn, Query query) {
        return query(Section.BLOCKCHAIN_STATE_ARCHIVALS, chainUrn, query);
    }

    /** Queries {@code blockchain.states} under a chain. */
    default T queryBlockchainStates(String chainUrn, Query query) {
        return query(Section.BLOCKCHAIN_STATES, chainUrn, query);
    }

    /** Queries {@code blockchain.transactions} under a chain. */
    default T queryBlockchainTransactions(String chainUrn, Query query) {
        return query(Section.BLOCKCHAIN_TRANSACTIONS, chainUrn, query);
    }

    /** Queries {@code lifecycle.conditions} under a transaction type. */
    default T queryLifecycleConditions(String transactionTypeUrn, Query query) {
        return query(Section.LIFECYCLE_CONDITIONS, transactionTypeUrn, query);
    }

    /** Queries {@code lifecycle.events} under a transaction type. */
    default T queryLifecycleEvents(String transactionTypeUrn, Query query) {
        return query(Section.LIFECYCLE_EVENTS, transactionTypeUrn, query);
    }

    /** Queries {@code lifecycle.legs} under a transaction type. */
    default T queryLifecycleLegs(String transactionTypeUrn, Query query) {
        return query(Section.LIFECYCLE_LEGS, transactionTypeUrn, query);
    }

    /** Queries {@code lifecycle.signals}. */
    default T queryLifecycleSignals(Query query) {
        return query(Section.LIFECYCLE_SIGNALS, null, query);
    }

    /** Queries {@code lifecycle.stepOutcomes} under a transaction type. */
    default T queryLifecycleStepOutcomes(String transactionTypeUrn, Query query) {
        return query(Section.LIFECYCLE_STEP_OUTCOMES, transactionTypeUrn, query);
    }

    /** Queries {@code lifecycle.stepStarts} under a transaction type. */
    default T queryLifecycleStepStarts(String transactionTypeUrn, Query query) {
        return query(Section.LIFECYCLE_STEP_STARTS, transactionTypeUrn, query);
    }

    /** Queries {@code lifecycle.steps} under a transaction type. */
    default T queryLifecycleSteps(String transactionTypeUrn, Query query) {
        return query(Section.LIFECYCLE_STEPS, transactionTypeUrn, query);
    }

    /** Queries {@code lifecycle.transactionOutcomes} under a transaction type. */
    default T queryLifecycleTransactionOutcomes(String transactionTypeUrn, Query query) {
        return query(Section.LIFECYCLE_TRANSACTION_OUTCOMES, transactionTypeUrn, query);
    }

    /** Queries {@code lifecycle.transactionTypes}. */
    default T queryLifecycleTransactionTypes(Query query) {
        return query(Section.LIFECYCLE_TRANSACTION_TYPES, null, query);
    }

    /** Queries {@code lifecycle.transactions} under a transaction type. */
    default T queryLifecycleTransactions(String transactionTypeUrn, Query query) {
        return query(Section.LIFECYCLE_TRANSACTIONS, transactionTypeUrn, query);
    }

    /** Queries {@code registry.assetIdentifiers}. */
    default T queryRegistryAssetIdentifiers(Query query) {
        return query(Section.REGISTRY_ASSET_IDENTIFIERS, null, query);
    }

    /** Queries {@code registry.assets}. */
    default T queryRegistryAssets(Query query) {
        return query(Section.REGISTRY_ASSETS, null, query);
    }

    /** Queries {@code registry.contractIdentifiers}. */
    default T queryRegistryContractIdentifiers(Query query) {
        return query(Section.REGISTRY_CONTRACT_IDENTIFIERS, null, query);
    }

    /** Queries {@code registry.contracts}. */
    default T queryRegistryContracts(Query query) {
        return query(Section.REGISTRY_CONTRACTS, null, query);
    }

    /** Queries {@code registry.parties}. */
    default T queryRegistryParties(Query query) {
        return query(Section.REGISTRY_PARTIES, null, query);
    }

    /** Queries {@code registry.partyIdentifiers}. */
    default T queryRegistryPartyIdentifiers(Query query) {
        return query(Section.REGISTRY_PARTY_IDENTIFIERS, null, query);
    }

    /** Queries {@code registry.walletIdentifiers}. */
    default T queryRegistryWalletIdentifiers(Query query) {
        return query(Section.REGISTRY_WALLET_IDENTIFIERS, null, query);
    }

    /** Queries {@code registry.wallets}. */
    default T queryRegistryWallets(Query query) {
        return query(Section.REGISTRY_WALLETS, null, query);
    }

    /** Queries {@code token.balanceChanges} under a token. */
    default T queryTokenBalanceChanges(String tokenUrn, Query query) {
        return query(Section.TOKEN_BALANCE_CHANGES, tokenUrn, query);
    }

    /** Queries {@code token.balances} under a token. */
    default T queryTokenBalances(String tokenUrn, Query query) {
        return query(Section.TOKEN_BALANCES, tokenUrn, query);
    }

    /** Queries {@code token.coinSpends} under a token. */
    default T queryTokenCoinSpends(String tokenUrn, Query query) {
        return query(Section.TOKEN_COIN_SPENDS, tokenUrn, query);
    }

    /** Queries {@code token.coins} under a token. */
    default T queryTokenCoins(String tokenUrn, Query query) {
        return query(Section.TOKEN_COINS, tokenUrn, query);
    }

    /** Queries {@code token.lockReleases} under a token. */
    default T queryTokenLockReleases(String tokenUrn, Query query) {
        return query(Section.TOKEN_LOCK_RELEASES, tokenUrn, query);
    }

    /** Queries {@code token.locks} under a token. */
    default T queryTokenLocks(String tokenUrn, Query query) {
        return query(Section.TOKEN_LOCKS, tokenUrn, query);
    }

    /** Queries {@code token.tokens}. */
    default T queryTokenTokens(Query query) {
        return query(Section.TOKEN_TOKENS, null, query);
    }

    /** Queries {@code token.transfers} under a token. */
    default T queryTokenTransfers(String tokenUrn, Query query) {
        return query(Section.TOKEN_TRANSFERS, tokenUrn, query);
    }
}
