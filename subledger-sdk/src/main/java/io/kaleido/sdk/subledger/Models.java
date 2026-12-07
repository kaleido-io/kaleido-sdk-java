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

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.introspect.Annotated;
import com.fasterxml.jackson.databind.introspect.JacksonAnnotationIntrospector;
import io.kaleido.sdk.core.JSON;

/**
 * How the model types are written as JSON. A field that was not set is left out, also one the
 * OpenAPI document calls required: the generated types would write that as {@code null}, and the
 * service is the judge of what a request needs.
 */
final class Models {

    static final ObjectMapper MAPPER = JSON.MAPPER.copy().setAnnotationIntrospector(new OmitNulls());

    private Models() {}

    /** The value as JSON, without the fields that were not set. */
    static JsonNode tree(Object value) {
        return MAPPER.valueToTree(value);
    }

    private static final class OmitNulls extends JacksonAnnotationIntrospector {
        private static final long serialVersionUID = 1L;

        @Override
        public JsonInclude.Value findPropertyInclusion(Annotated annotated) {
            return JsonInclude.Value.construct(JsonInclude.Include.NON_NULL, JsonInclude.Include.ALWAYS);
        }
    }
}
