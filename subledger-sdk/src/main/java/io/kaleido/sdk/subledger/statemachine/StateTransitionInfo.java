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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The info the machine writes on each state transition.
 *
 * @param path           where the transition that made the move sits in the definition:
 *                       {@code initial}, {@code then}, or a path such as {@code stepOutcome.report}
 * @param plannedSteps   the steps chosen on entering the state, in the order they run
 * @param expectedStates the states expected to follow the state entered
 */
public record StateTransitionInfo(String path, List<String> plannedSteps, List<String> expectedStates) {

    public StateTransitionInfo {
        plannedSteps = List.copyOf(plannedSteps);
        expectedStates = List.copyOf(expectedStates);
    }

    /** The info as a state transition holds it. */
    public Map<String, Object> toMap() {
        var map = new LinkedHashMap<String, Object>();
        map.put("path", path);
        map.put("plannedSteps", plannedSteps);
        map.put("expectedStates", expectedStates);
        return map;
    }

    /**
     * Reads the info of a state transition the machine wrote.
     *
     * @throws StateMachineException when it is not what the machine writes
     */
    public static StateTransitionInfo parse(Map<String, Object> info) {
        if (info == null || !(info.get("path") instanceof String path)) {
            throw new StateMachineException("A state transition's info has no path: " + info);
        }
        return new StateTransitionInfo(path, strings(info, "plannedSteps"), strings(info, "expectedStates"));
    }

    private static List<String> strings(Map<String, Object> info, String field) {
        if (!(info.get(field) instanceof List<?> list)) {
            throw new StateMachineException("A state transition's info has no " + field + ": " + info);
        }
        var strings = new ArrayList<String>();
        for (var value : list) {
            if (!(value instanceof String string)) {
                throw new StateMachineException("A state transition's info has a " + field
                        + " that is not a string: " + info);
            }
            strings.add(string);
        }
        return strings;
    }
}
