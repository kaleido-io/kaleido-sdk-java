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

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * A query over one collection: filters that must all match, then sorting and paging. A label is
 * filtered as the field {@code label.<key>}.
 *
 * <pre>{@code
 * Query.create().eq("label.uetr", "demo-uetr-tx1").sort("-created").limit(25)
 * }</pre>
 *
 * <p>A filter value is a string, a number or a boolean.
 */
public final class Query {

    /** The comparisons of a field with one value, by their JSON names. */
    private static final Set<String> OPERATORS = new TreeSet<>(List.of("equal", "eq", "neq", "contains",
            "startsWith", "endsWith", "lessThan", "lt", "lessThanOrEqual", "lte", "greaterThan", "gt",
            "greaterThanOrEqual", "gte"));

    private final ObjectNode query = JSON.MAPPER.createObjectNode();

    private Query() {
    }

    public static Query create() {
        return new Query();
    }

    public Query eq(String field, Object value) {
        return where("equal", field, value);
    }

    public Query neq(String field, Object value) {
        return where("neq", field, value);
    }

    public Query contains(String field, Object value) {
        return where("contains", field, value);
    }

    public Query startsWith(String field, Object value) {
        return where("startsWith", field, value);
    }

    public Query endsWith(String field, Object value) {
        return where("endsWith", field, value);
    }

    public Query lt(String field, Object value) {
        return where("lessThan", field, value);
    }

    public Query lte(String field, Object value) {
        return where("lessThanOrEqual", field, value);
    }

    public Query gt(String field, Object value) {
        return where("greaterThan", field, value);
    }

    public Query gte(String field, Object value) {
        return where("greaterThanOrEqual", field, value);
    }

    /** Matches when the field is one of {@code values}. */
    public Query in(String field, Object... values) {
        return whereAny("in", field, values);
    }

    /** Matches when the field is one of {@code values}. */
    public Query in(String field, Collection<?> values) {
        return whereAny("in", field, values.toArray());
    }

    /** Matches when the field is none of {@code values}. */
    public Query notIn(String field, Object... values) {
        return whereAny("nin", field, values);
    }

    /** Matches when the field is none of {@code values}. */
    public Query notIn(String field, Collection<?> values) {
        return whereAny("nin", field, values.toArray());
    }

    /** Matches when the field is unset. */
    public Query isNull(String field) {
        query.withArray("null").addObject().put("field", field);
        return this;
    }

    /** Matches when the field is set. */
    public Query isNotNull(String field) {
        query.withArray("null").addObject().put("field", field).put("not", true);
        return this;
    }

    /** Matches when any of {@code alternatives} does; only their filters are used. */
    public Query or(Query... alternatives) {
        return combine("or", alternatives);
    }

    /** Matches when all of {@code conditions} do; only their filters are used. */
    public Query and(Query... conditions) {
        return combine("and", conditions);
    }

    /**
     * Adds a filter with any operator and modifiers.
     *
     * @param operator        the filter's JSON name, such as {@code equal} or {@code startsWith}
     * @param not             negate the comparison; not supported by every operator
     * @param caseInsensitive compare ignoring case; not supported by every operator
     */
    public Query where(String operator, String field, Object value, boolean not, boolean caseInsensitive) {
        if (!OPERATORS.contains(operator)) {
            throw new IllegalArgumentException(operator + " is not a comparison: use one of " + OPERATORS);
        }
        var term = query.withArray(operator).addObject().put("field", field);
        term.set("value", JSON.MAPPER.valueToTree(value));
        if (not) {
            term.put("not", true);
        }
        if (caseInsensitive) {
            term.put("caseInsensitive", true);
        }
        return this;
    }

    private Query where(String operator, String field, Object value) {
        return where(operator, field, value, false, false);
    }

    private Query whereAny(String operator, String field, Object... values) {
        var list = query.withArray(operator).addObject().put("field", field).putArray("values");
        for (var value : values) {
            list.add(JSON.MAPPER.valueToTree(value));
        }
        return this;
    }

    private Query combine(String operator, Query... queries) {
        // Copied first, as one of them may be this query.
        var copies = new ArrayList<ObjectNode>();
        for (var q : queries) {
            copies.add(q.query.deepCopy().without(List.of("sort", "skip", "limit", "fields")));
        }
        if (!copies.isEmpty()) {
            query.withArray(operator).addAll(copies);
        }
        return this;
    }

    /** Fields to sort by; a {@code -} prefix sorts that field descending. */
    public Query sort(String... fields) {
        var sort = query.putArray("sort");
        for (var field : fields) {
            sort.add(field);
        }
        return this;
    }

    public Query skip(long skip) {
        query.put("skip", skip);
        return this;
    }

    public Query limit(long limit) {
        query.put("limit", limit);
        return this;
    }

    /** The fields to return, instead of all of them. */
    public Query fields(String... fields) {
        var list = query.putArray("fields");
        for (var field : fields) {
            list.add(field);
        }
        return this;
    }

    /** The query, as it is sent. */
    @JsonValue
    public ObjectNode json() {
        return query.deepCopy();
    }

    @Override
    public String toString() {
        return "Query" + query;
    }
}
