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
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.kaleido.sdk.core.JSON;

/**
 * Queries over any mix of sections, answered in one request.
 *
 * <pre>{@code
 * var result = subledger.bulkQuery(new BulkQuery()
 *         .query(Section.LIFECYCLE_TRANSACTIONS, "td-transfer", Query.create().eq("label.uetr", "demo-uetr-tx1"))
 *         .query(Section.REGISTRY_ASSETS, Query.create().limit(10))
 *         .includeChildren(true));
 * }</pre>
 */
public final class BulkQuery {

    private final ObjectNode body = JSON.MAPPER.createObjectNode();

    /** Queries a section that is not under a root, such as assets or books. */
    public BulkQuery query(Section.Unscoped<?, ?> section, Query query) {
        return add(section, null, query);
    }

    /**
     * Queries a section under a root. A section takes one query per call, so several roots, or
     * several queries of one root, can be asked at once.
     *
     * @param root the book, chain, token or transaction type, as a ref or a full URN
     */
    public BulkQuery query(Section.Scoped<?, ?> section, String root, Query query) {
        return add(section, root, query);
    }

    private BulkQuery add(Section<?, ?> section, String root, Query query) {
        section.checkRoot(root);
        var module = body.withObject(section.module().key());
        if (!section.scoped() && module.has(section.key())) {
            throw new IllegalArgumentException(section.path() + " takes a single query, and already has one");
        }
        ObjectNode entry = section.scoped() ? module.withArray(section.key()).addObject()
                : module.putObject(section.key());
        if (section.scoped()) {
            entry.put(section.module().rootField(), root);
        }
        entry.setAll(query.json());
        return this;
    }

    /** Load each composite's nested children, such as a journal entry's postings. Off by default. */
    public BulkQuery includeChildren(boolean includeChildren) {
        body.withObject("options").put("includeChildren", includeChildren);
        return this;
    }

    /** Embed the wallet, party, asset or contract each identifier names. Off by default. */
    public BulkQuery includeSubject(boolean includeSubject) {
        body.withObject("options").put("includeSubject", includeSubject);
        return this;
    }

    /** The body, as it is sent. */
    @JsonValue
    public ObjectNode json() {
        return body.deepCopy();
    }

    @Override
    public String toString() {
        return "BulkQuery" + body;
    }
}
