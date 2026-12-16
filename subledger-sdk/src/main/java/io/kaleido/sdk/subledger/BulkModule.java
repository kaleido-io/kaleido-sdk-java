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

/** A top-level group of a bulk body. Each has one field that names the root of its scoped sections. */
public enum BulkModule {
    REGISTRY("registry", null),
    ACCOUNTING("accounting", "bookUrn"),
    BLOCKCHAIN("blockchain", "chainUrn"),
    TOKEN("token", "tokenUrn"),
    LIFECYCLE("lifecycle", "transactionTypeUrn"),
    DATA("data", "storeUrn");

    private final String key;
    private final String rootField;

    BulkModule(String key, String rootField) {
        this.key = key;
        this.rootField = rootField;
    }

    /** The module's field in a bulk body. */
    public String key() {
        return key;
    }

    /** The field that names the root of the module's scoped sections, null when it has none. */
    public String rootField() {
        return rootField;
    }
}
