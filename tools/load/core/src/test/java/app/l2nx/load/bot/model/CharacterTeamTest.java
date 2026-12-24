/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CharacterTeamTest {
    @Nested
    class OfIndex {
        @ParameterizedTest(name = "{0}")
        @CsvSource({"0, 1", "1, 2", "10, 1", "499, 2"})
        void ofIndex_shouldGoByParity(int index, int expected) {
            assertThat(CharacterTeam.ofIndex(index)).isEqualTo(expected);
        }
    }
}
