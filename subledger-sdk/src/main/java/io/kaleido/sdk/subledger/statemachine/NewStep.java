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

package io.kaleido.sdk.subledger.statemachine;

import java.util.Map;

/**
 * A step as the machine writes it.
 *
 * @param name   the step's name, which {@code prepareStep} cannot change
 * @param labels its labels; null for none. The machine adds the {@code state} label
 * @param info   its info; null for none
 */
public record NewStep(String name, Map<String, String> labels, Map<String, Object> info) {

    public NewStep withLabels(Map<String, String> labels) {
        return new NewStep(name, labels, info);
    }

    public NewStep withInfo(Map<String, Object> info) {
        return new NewStep(name, labels, info);
    }
}
