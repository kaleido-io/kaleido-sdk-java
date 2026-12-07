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

/**
 * How one section of a bulk upsert is written. The service needs an {@code updateStrategy} for
 * every section, and a {@code labelStrategy} for a section whose items carry labels.
 *
 * <p>As the argument to {@link BulkUpsertBuilder#configure}, only the fields set override the
 * builder's defaults.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SectionSettings(UpdateStrategy updateStrategy, LabelStrategy labelStrategy, ReturnOptions options) {

    /** Settings with nothing set, to build overrides from. */
    public static final SectionSettings NONE = new SectionSettings(null, null, null);

    public static SectionSettings of(UpdateStrategy updateStrategy) {
        return new SectionSettings(updateStrategy, null, null);
    }

    public static SectionSettings of(UpdateStrategy updateStrategy, LabelStrategy labelStrategy) {
        return new SectionSettings(updateStrategy, labelStrategy, null);
    }

    public SectionSettings withUpdateStrategy(UpdateStrategy updateStrategy) {
        return new SectionSettings(updateStrategy, labelStrategy, options);
    }

    public SectionSettings withLabelStrategy(LabelStrategy labelStrategy) {
        return new SectionSettings(updateStrategy, labelStrategy, options);
    }

    public SectionSettings withOptions(ReturnOptions options) {
        return new SectionSettings(updateStrategy, labelStrategy, options);
    }

    /** These settings, with each field {@code overrides} sets taken from it. */
    SectionSettings overriddenBy(SectionSettings overrides) {
        if (overrides == null) {
            return this;
        }
        return new SectionSettings(
                overrides.updateStrategy != null ? overrides.updateStrategy : updateStrategy,
                overrides.labelStrategy != null ? overrides.labelStrategy : labelStrategy,
                overrides.options != null ? overrides.options : options);
    }
}
