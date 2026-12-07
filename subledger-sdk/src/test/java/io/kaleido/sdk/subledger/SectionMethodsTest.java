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

import io.kaleido.sdk.subledger.model.PostingInput;
import io.kaleido.sdk.subledger.model.SectionItems;
import io.kaleido.sdk.subledger.model.SectionRows;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Checks that every {@link Section} has its named methods, so a new section is not half added. */
class SectionMethodsTest {

    private static String name(Section<?, ?> section) {
        var key = section.key();
        return section.module().key() + Character.toUpperCase(key.charAt(0)) + key.substring(1);
    }

    private static String prefixed(String prefix, Section<?, ?> section) {
        var name = name(section);
        return prefix + Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    private static List<Method> named(Class<?> type, String name) {
        return Arrays.stream(type.getMethods()).filter(method -> method.getName().equals(name)).toList();
    }

    @Test
    void everySectionCanBeQueriedAndRead() {
        for (var section : Section.values()) {
            var query = named(SectionQueries.class, prefixed("query", section));
            assertEquals(1, query.size(), section.path());
            assertEquals(section.scoped() ? 2 : 1, query.getFirst().getParameterCount(), section.path());
            assertEquals(1, named(SectionItems.class, name(section)).size(), section.path());
        }
    }

    @Test
    void everyWritableSectionCanBeWritten() {
        for (var section : Section.values()) {
            var entries = named(SectionEntries.class, prefixed("add", section));
            var rows = named(SectionRows.class, name(section));
            var adders = Arrays.stream(SectionAdders.class.getMethods())
                    .filter(method -> method.getName().startsWith("add" + capital(section.module().key())))
                    .filter(method -> Arrays.asList(method.getParameterTypes()).contains(section.inputType()))
                    .filter(method -> (method.getParameterTypes()[0] == String.class) == section.scoped())
                    .toList();
            if (section.writable()) {
                assertEquals(1, entries.size(), section.path());
                assertEquals(1, rows.size(), section.path());
                assertFalse(adders.isEmpty(), section.path());
            } else {
                assertTrue(entries.isEmpty(), section.path());
                assertTrue(rows.isEmpty(), section.path());
            }
        }
    }

    @Test
    void aFieldThatWasNotSetIsLeftOut() {
        // The OpenAPI document calls effectiveTime required; it is still left out when not set.
        var posting = new PostingInput().accountUrn("cash").amount("1");
        assertEquals("{\"accountUrn\":\"cash\",\"amount\":\"1\"}", Models.tree(posting).toString());
    }

    private static String capital(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
