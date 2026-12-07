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

package io.kaleido.subledger.sample.erc20;

import java.util.Locale;
import java.util.Map;

/**
 * The token the indexer follows, read from the environment.
 *
 * @param contractAddress the ERC-20 contract, lowercased ({@code ERC20_CONTRACT_ADDRESS})
 * @param name            the token's name in the Subledger ({@code ERC20_NAME}, default {@code erc20})
 * @param symbol          the token's symbol, which also names its asset ({@code ERC20_SYMBOL}, default {@code TKN})
 * @param decimals        the token's decimals ({@code ERC20_DECIMALS}, default 18)
 * @param chain           the chain's name in the Subledger ({@code ERC20_CHAIN}, default {@code ethereum})
 * @param chainId         the chain's EIP-155 id ({@code ERC20_CHAIN_ID}, default 1)
 */
public record Erc20Config(String contractAddress, String name, String symbol, int decimals, String chain,
                          String chainId) {

    public static Erc20Config fromEnv() {
        return from(System.getenv());
    }

    static Erc20Config from(Map<String, String> env) {
        var address = env.get("ERC20_CONTRACT_ADDRESS");
        if (address == null || address.isBlank()) {
            throw new IllegalStateException("Set ERC20_CONTRACT_ADDRESS to the contract to index");
        }
        return new Erc20Config(address.toLowerCase(Locale.ROOT),
                env.getOrDefault("ERC20_NAME", "erc20"),
                env.getOrDefault("ERC20_SYMBOL", "TKN"),
                Integer.parseInt(env.getOrDefault("ERC20_DECIMALS", "18")),
                env.getOrDefault("ERC20_CHAIN", "ethereum"),
                env.getOrDefault("ERC20_CHAIN_ID", "1"));
    }

    /** The canonical URN of the chain. */
    String chainUrn() {
        return "urn:kld:chain=" + chain;
    }

    /** The canonical URN of a transaction on the chain. */
    String transactionUrn(String hash) {
        return chainUrn() + ":transaction=" + hash;
    }
}
