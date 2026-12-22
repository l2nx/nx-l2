/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SchemeBufferTest {
    @ParameterizedTest
    @ValueSource(strings = {"Raid", "PvP 2", "Осада!"})
    void isSchemeName_shouldTakeLettersDigitsAndPunctuation(String name) {
        assertThat(SchemeBuffer.isSchemeName(name)).isTrue();
    }

    // The last three are letters the collation of the column does not see: such a name equals the empty one.
    @ParameterizedTest
    @ValueSource(strings = {"", " ", "-", "a_b", "\u0640", "\u07FA", "\uFE73"})
    void isSchemeName_shouldRefuseEverythingElse(String name) {
        assertThat(SchemeBuffer.isSchemeName(name)).isFalse();
    }
}
