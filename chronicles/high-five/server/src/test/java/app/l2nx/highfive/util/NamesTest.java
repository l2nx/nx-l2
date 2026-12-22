/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NamesTest {
    @ParameterizedTest
    @ValueSource(strings = {"Alice", "Рекс", "Łódź", "Ζευς", "기사", "騎士", "ナイト", "サーバー", "1st"})
    void isPlain_shouldTakeLettersAndDigits(String name) {
        assertThat(Names.isPlain(name)).isTrue();
    }

    /** Among them the letters a collation does not see: tatweel, the NKo and the Hangul filler. */
    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                " ",
                "Al ice",
                "a_b",
                "\u0640\u0640",
                "Rex\u0640",
                "\u07FA",
                "\uFE73",
                "\u3164",
                "\u200B",
                "e\u0301"
            })
    void isPlain_shouldRefuseEverythingElse(String name) {
        assertThat(Names.isPlain(name)).isFalse();
    }
}
