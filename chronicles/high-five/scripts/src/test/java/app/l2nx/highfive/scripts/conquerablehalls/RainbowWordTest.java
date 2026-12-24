/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.conquerablehalls;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Collectors;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RainbowWordTest {
    /** 8044 is no letter. */
    @ParameterizedTest
    @CsvSource({
        "BABYDUCK, 8036x2 8035x1 8055x1 8038x1 8053x1 8037x1 8045x1",
        "KINGFISHER, 8045x1 8043x2 8047x1 8041x1 8040x1 8051x1 8042x1 8039x1 8050x1",
        "RAINBOW, 8050x1 8035x1 8043x1 8047x1 8036x1 8048x1 8054x1"
    })
    void letters_shouldBeTheItemsOfTheWord(RainbowWord word, String items) {
        assertThat(word.letters().stream()
                        .map(letter -> letter.getId() + "x" + letter.getCount())
                        .collect(Collectors.joining(" ")))
                .isEqualTo(items);
    }

    @ParameterizedTest(name = "{0}, a roll of {1}")
    @CsvSource({
        "TRITON, 69, 8030", "TRITON, 70, 8031", "TRITON, 80, 8032", "TRITON, 90, 8033",
        "SPRING, 9, 8030", "SPRING, 10, 8031", "SPRING, 40, 8032", "SPRING, 70, 8033"
    })
    void drink_shouldBeNectarForMostWords(RainbowWord word, int roll, int drink) {
        assertThat(word.drink(roll)).isEqualTo(drink);
    }

    @ParameterizedTest(name = "a roll of {0}")
    @CsvSource({"0, 8035", "5, 8035", "6, 8036", "45, 8043", "46, 8045", "95, 8054", "96, 8055", "99, 8055"})
    void letterOfAChest_shouldBeAnyLetter(int roll, int item) {
        assertThat(RainbowWord.letterOfAChest(roll)).isEqualTo(item);
    }
}
