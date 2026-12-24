/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LoadBotIdentityTest {
    @Nested
    class IndexIn {
        @ParameterizedTest(name = "{0}")
        @CsvSource({"load0, 0", "loadh10, 10", "loads2599, 2599", "Watcher, ", "'', ", "a12345678901, "})
        void indexIn_shouldBeTheNumberTheNameEndsIn(String name, Integer expected) {
            assertThat(LoadBotIdentity.indexIn(name)).isEqualTo(expected);
        }
    }
}
