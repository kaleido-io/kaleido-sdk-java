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

import com.fasterxml.jackson.core.JsonProcessingException;
import io.kaleido.sdk.core.JSON;
import io.kaleido.sdk.core.http.ServiceClientException;

import java.util.Optional;
import java.util.regex.Pattern;

/** The Subledger's error codes that callers commonly branch on, and how to read one from a failure. */
public final class SubledgerErrors {
    private SubledgerErrors() {}

    /** A unique key already exists (HTTP 409). */
    public static final String UNIQUE_CONFLICT = "KA240201";
    /** A parent reference does not resolve (HTTP 404). */
    public static final String PARENT_NOT_FOUND = "KA240202";
    /** The change conflicts with a reference between resources (HTTP 409). */
    public static final String FOREIGN_KEY_VIOLATION = "KA240278";
    /** A bulk write names the same URN twice (HTTP 400). */
    public static final String DUPLICATE_URN = "KA240225";

    private static final Pattern CODE = Pattern.compile("\\bKA\\d{6}\\b");

    /**
     * The {@code KAxxxxxx} code of a failed request, read from the response body, else from the
     * exception's message.
     */
    public static Optional<String> code(Throwable error) {
        if (error instanceof ServiceClientException e && e.body() != null) {
            // The body's error field starts with the code; other text may mention other codes.
            for (var text : new String[] {errorField(e.body()), e.body()}) {
                var inText = text == null ? null : CODE.matcher(text);
                if (inText != null && inText.find()) {
                    return Optional.of(inText.group());
                }
            }
        }
        if (error != null && error.getMessage() != null) {
            var inMessage = CODE.matcher(error.getMessage());
            if (inMessage.find()) {
                return Optional.of(inMessage.group());
            }
        }
        return Optional.empty();
    }

    /** The {@code error} field of a JSON error body, or null. */
    private static String errorField(String body) {
        try {
            var field = JSON.MAPPER.readTree(body).path("error");
            return field.isTextual() ? field.asText() : null;
        } catch (JsonProcessingException e) {
            return null;
        }
    }
}
