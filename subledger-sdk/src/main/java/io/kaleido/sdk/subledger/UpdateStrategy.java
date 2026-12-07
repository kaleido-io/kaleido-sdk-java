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

import com.fasterxml.jackson.annotation.JsonValue;

/** What a bulk upsert does with an item whose row already exists. */
public enum UpdateStrategy {
    /** Create the row; fail when it exists. */
    CREATE_ONLY("create_only"),
    /** Create the row; leave an existing one as it is. */
    CREATE_OR_IGNORE("create_or_ignore"),
    /** Create the row; replace an existing one. */
    CREATE_OR_REPLACE("create_or_replace");

    private final String value;

    UpdateStrategy(String value) {
        this.value = value;
    }

    @JsonValue
    public String value() {
        return value;
    }
}
