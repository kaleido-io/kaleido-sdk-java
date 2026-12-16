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

/**
 * A machine could not evaluate an event: a transition broke what its definition declares (it
 * went to a state outside its {@code to}, or gave an outcome on a move to a state that is not
 * final), or the transaction holds something the machine cannot read. A definition that is
 * itself invalid is refused earlier, with {@link IllegalArgumentException}, when it is built.
 */
public class StateMachineException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public StateMachineException(String message) {
        super(message);
    }

    public StateMachineException(String message, Throwable cause) {
        super(message, cause);
    }
}
