/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.communityboard.view.BoardShown;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BoardPartsTest {
    @ParameterizedTest(name = "{0} characters: {1}, {2}, {3}")
    @CsvSource({
        "1, 1, 4, 4",
        "0, 0, 4, 4",
        "16250, 16250, 0, 4",
        "32500, 16250, 16250, 0",
        "16251, 16250, 1, 4",
        "48749, 16250, 16250, 16249"
    })
    void of_shouldCutAPageIntoThreeParts(int length, int first, int second, int third) {
        final List<String> actual = BoardParts.of(new BoardShown("x".repeat(length), null));

        assertThat(actual).extracting(part -> part.length() - "101\b".length()).containsExactly(first, second, third);
    }

    @Test
    void of_shouldSayThatAPageIsTooLong() {
        final List<String> actual = BoardParts.of(new BoardShown("x".repeat(48_750), null));

        assertThat(actual.getFirst()).contains("HTML was too long");
    }
}
