/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class WrittenItemsTest {
    @ParameterizedTest
    @CsvSource({"57x1, 57, 1", "57x0.5, 57, 0.5", "21747x0, 21747, 0"})
    void rate_shouldBeReadWithItsItem(String written, int itemId, float rate) {
        assertThat(ItemRate.of(written)).isEqualTo(new ItemRate(itemId, rate));
    }

    @ParameterizedTest
    @ValueSource(strings = {"57", "57,2", "57x", "57x-1"})
    void rate_shouldBeRefused_whenItIsNone(String written) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> ItemRate.of(written))
                .withMessageContaining(written);
    }

    @Test
    void drop_shouldBeRead_withOneAmountOrTwo() {
        assertThat(ExtraDrop.of("4356x1-2 100%")).isEqualTo(new ExtraDrop(4_356, 1, 2, 100));
        assertThat(ExtraDrop.of("4356x3 2.5%")).isEqualTo(new ExtraDrop(4_356, 3, 3, 2.5));
    }

    @ParameterizedTest
    @ValueSource(strings = {"4356", "4356x1-2", "4356,1,2,100", "4356x2-1 5%"})
    void drop_shouldBeRefused_whenItIsNone(String written) {
        assertThatIllegalArgumentException().isThrownBy(() -> ExtraDrop.of(written));
    }
}
