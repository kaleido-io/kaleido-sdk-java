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
 * A method for each section a bulk upsert can write, to add an entry to it.
 *
 * @param <T> the type the methods return, for chaining
 */
public interface SectionEntries<T> {

    /**
     * Adds an entry for a section.
     *
     * @param root the root of a scoped section, as a ref or a full URN; null for the others
     */
    <I> T add(Section<I, ?> section, String root, SectionSettings settings, List<? extends I> items);

    /** Adds an entry for {@code accounting.accounts} under a book. */
    default T addAccountingAccounts(String bookUrn, SectionSettings settings,
            List<AccountInput> items) {
        return add(Section.ACCOUNTING_ACCOUNTS, bookUrn, settings, items);
    }

    /** Adds the entry for {@code accounting.books}. */
    default T addAccountingBooks(SectionSettings settings,
            List<BookInput> items) {
        return add(Section.ACCOUNTING_BOOKS, null, settings, items);
    }

    /** Adds an entry for {@code accounting.holdReleases} under a book. */
    default T addAccountingHoldReleases(String bookUrn, SectionSettings settings,
            List<HoldReleaseInput> items) {
        return add(Section.ACCOUNTING_HOLD_RELEASES, bookUrn, settings, items);
    }

    /** Adds an entry for {@code accounting.holds} under a book. */
    default T addAccountingHolds(String bookUrn, SectionSettings settings,
            List<HoldInput> items) {
        return add(Section.ACCOUNTING_HOLDS, bookUrn, settings, items);
    }

    /** Adds an entry for {@code accounting.journalEntries} under a book. */
    default T addAccountingJournalEntries(String bookUrn, SectionSettings settings,
            List<JournalEntryInput> items) {
        return add(Section.ACCOUNTING_JOURNAL_ENTRIES, bookUrn, settings, items);
    }

    /** Adds an entry for {@code accounting.walletAssignments} under a book. */
    default T addAccountingWalletAssignments(String bookUrn, SectionSettings settings,
            List<WalletAssignmentInput> items) {
        return add(Section.ACCOUNTING_WALLET_ASSIGNMENTS, bookUrn, settings, items);
    }

    /** Adds an entry for {@code accounting.walletUnassignments} under a book. */
    default T addAccountingWalletUnassignments(String bookUrn, SectionSettings settings,
            List<WalletUnassignmentInput> items) {
        return add(Section.ACCOUNTING_WALLET_UNASSIGNMENTS, bookUrn, settings, items);
    }

    /** Adds an entry for {@code blockchain.accounts} under a chain. */
    default T addBlockchainAccounts(String chainUrn, SectionSettings settings,
            List<ChainAccountInput> items) {
        return add(Section.BLOCKCHAIN_ACCOUNTS, chainUrn, settings, items);
    }

    /** Adds an entry for {@code blockchain.blocks} under a chain. */
    default T addBlockchainBlocks(String chainUrn, SectionSettings settings,
            List<BlockInput> items) {
        return add(Section.BLOCKCHAIN_BLOCKS, chainUrn, settings, items);
    }

    /** Adds the entry for {@code blockchain.chains}. */
    default T addBlockchainChains(SectionSettings settings,
            List<ChainInput> items) {
        return add(Section.BLOCKCHAIN_CHAINS, null, settings, items);
    }

    /** Adds an entry for {@code blockchain.deployments} under a chain. */
    default T addBlockchainDeployments(String chainUrn, SectionSettings settings,
            List<DeploymentInput> items) {
        return add(Section.BLOCKCHAIN_DEPLOYMENTS, chainUrn, settings, items);
    }

    /** Adds an entry for {@code blockchain.events} under a chain. */
    default T addBlockchainEvents(String chainUrn, SectionSettings settings,
            List<ChainEventInput> items) {
        return add(Section.BLOCKCHAIN_EVENTS, chainUrn, settings, items);
    }

    /** Adds an entry for {@code blockchain.stateArchivals} under a chain. */
    default T addBlockchainStateArchivals(String chainUrn, SectionSettings settings,
            List<StateArchivalInput> items) {
        return add(Section.BLOCKCHAIN_STATE_ARCHIVALS, chainUrn, settings, items);
    }

    /** Adds an entry for {@code blockchain.states} under a chain. */
    default T addBlockchainStates(String chainUrn, SectionSettings settings,
            List<StateInput> items) {
        return add(Section.BLOCKCHAIN_STATES, chainUrn, settings, items);
    }

    /** Adds an entry for {@code blockchain.transactions} under a chain. */
    default T addBlockchainTransactions(String chainUrn, SectionSettings settings,
            List<ChainTransactionInput> items) {
        return add(Section.BLOCKCHAIN_TRANSACTIONS, chainUrn, settings, items);
    }

    /** Adds an entry for {@code lifecycle.conditions} under a transaction type. */
    default T addLifecycleConditions(String transactionTypeUrn, SectionSettings settings,
            List<ConditionInput> items) {
        return add(Section.LIFECYCLE_CONDITIONS, transactionTypeUrn, settings, items);
    }

    /** Adds an entry for {@code lifecycle.legs} under a transaction type. */
    default T addLifecycleLegs(String transactionTypeUrn, SectionSettings settings,
            List<LegInput> items) {
        return add(Section.LIFECYCLE_LEGS, transactionTypeUrn, settings, items);
    }

    /** Adds the entry for {@code lifecycle.signals}. */
    default T addLifecycleSignals(SectionSettings settings,
            List<SignalInput> items) {
        return add(Section.LIFECYCLE_SIGNALS, null, settings, items);
    }

    /** Adds an entry for {@code lifecycle.stepOutcomes} under a transaction type. */
    default T addLifecycleStepOutcomes(String transactionTypeUrn, SectionSettings settings,
            List<StepOutcomeInput> items) {
        return add(Section.LIFECYCLE_STEP_OUTCOMES, transactionTypeUrn, settings, items);
    }

    /** Adds an entry for {@code lifecycle.stepStarts} under a transaction type. */
    default T addLifecycleStepStarts(String transactionTypeUrn, SectionSettings settings,
            List<StepStartInput> items) {
        return add(Section.LIFECYCLE_STEP_STARTS, transactionTypeUrn, settings, items);
    }

    /** Adds an entry for {@code lifecycle.steps} under a transaction type. */
    default T addLifecycleSteps(String transactionTypeUrn, SectionSettings settings,
            List<StepInput> items) {
        return add(Section.LIFECYCLE_STEPS, transactionTypeUrn, settings, items);
    }

    /** Adds an entry for {@code lifecycle.transactionOutcomes} under a transaction type. */
    default T addLifecycleTransactionOutcomes(String transactionTypeUrn, SectionSettings settings,
            List<TransactionOutcomeInput> items) {
        return add(Section.LIFECYCLE_TRANSACTION_OUTCOMES, transactionTypeUrn, settings, items);
    }

    /** Adds the entry for {@code lifecycle.transactionTypes}. */
    default T addLifecycleTransactionTypes(SectionSettings settings,
            List<TransactionTypeInput> items) {
        return add(Section.LIFECYCLE_TRANSACTION_TYPES, null, settings, items);
    }

    /** Adds an entry for {@code lifecycle.transactions} under a transaction type. */
    default T addLifecycleTransactions(String transactionTypeUrn, SectionSettings settings,
            List<TransactionInput> items) {
        return add(Section.LIFECYCLE_TRANSACTIONS, transactionTypeUrn, settings, items);
    }

    /** Adds the entry for {@code registry.assetIdentifiers}. */
    default T addRegistryAssetIdentifiers(SectionSettings settings,
            List<AssetIdentifierInput> items) {
        return add(Section.REGISTRY_ASSET_IDENTIFIERS, null, settings, items);
    }

    /** Adds the entry for {@code registry.assets}. */
    default T addRegistryAssets(SectionSettings settings,
            List<AssetInput> items) {
        return add(Section.REGISTRY_ASSETS, null, settings, items);
    }

    /** Adds the entry for {@code registry.contractIdentifiers}. */
    default T addRegistryContractIdentifiers(SectionSettings settings,
            List<ContractIdentifierInput> items) {
        return add(Section.REGISTRY_CONTRACT_IDENTIFIERS, null, settings, items);
    }

    /** Adds the entry for {@code registry.contracts}. */
    default T addRegistryContracts(SectionSettings settings,
            List<ContractInput> items) {
        return add(Section.REGISTRY_CONTRACTS, null, settings, items);
    }

    /** Adds the entry for {@code registry.parties}. */
    default T addRegistryParties(SectionSettings settings,
            List<PartyInput> items) {
        return add(Section.REGISTRY_PARTIES, null, settings, items);
    }

    /** Adds the entry for {@code registry.partyIdentifiers}. */
    default T addRegistryPartyIdentifiers(SectionSettings settings,
            List<PartyIdentifierInput> items) {
        return add(Section.REGISTRY_PARTY_IDENTIFIERS, null, settings, items);
    }

    /** Adds the entry for {@code registry.walletIdentifiers}. */
    default T addRegistryWalletIdentifiers(SectionSettings settings,
            List<WalletIdentifierInput> items) {
        return add(Section.REGISTRY_WALLET_IDENTIFIERS, null, settings, items);
    }

    /** Adds the entry for {@code registry.wallets}. */
    default T addRegistryWallets(SectionSettings settings,
            List<WalletInput> items) {
        return add(Section.REGISTRY_WALLETS, null, settings, items);
    }

    /** Adds an entry for {@code token.coinSpends} under a token. */
    default T addTokenCoinSpends(String tokenUrn, SectionSettings settings,
            List<CoinSpendInput> items) {
        return add(Section.TOKEN_COIN_SPENDS, tokenUrn, settings, items);
    }

    /** Adds an entry for {@code token.coins} under a token. */
    default T addTokenCoins(String tokenUrn, SectionSettings settings,
            List<CoinInput> items) {
        return add(Section.TOKEN_COINS, tokenUrn, settings, items);
    }

    /** Adds an entry for {@code token.lockReleases} under a token. */
    default T addTokenLockReleases(String tokenUrn, SectionSettings settings,
            List<LockReleaseInput> items) {
        return add(Section.TOKEN_LOCK_RELEASES, tokenUrn, settings, items);
    }

    /** Adds an entry for {@code token.locks} under a token. */
    default T addTokenLocks(String tokenUrn, SectionSettings settings,
            List<LockInput> items) {
        return add(Section.TOKEN_LOCKS, tokenUrn, settings, items);
    }

    /** Adds the entry for {@code token.tokens}. */
    default T addTokenTokens(SectionSettings settings,
            List<TokenInput> items) {
        return add(Section.TOKEN_TOKENS, null, settings, items);
    }

    /** Adds an entry for {@code token.transfers} under a token. */
    default T addTokenTransfers(String tokenUrn, SectionSettings settings,
            List<TransferInput> items) {
        return add(Section.TOKEN_TRANSFERS, tokenUrn, settings, items);
    }
}
