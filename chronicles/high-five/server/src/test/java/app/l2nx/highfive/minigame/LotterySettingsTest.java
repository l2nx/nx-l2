/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LotterySettingsTest {
    @ParameterizedTest(name = "{0}, {1} and {2}: paid {3}")
    @CsvSource({
        "0.6, 0.2, 0.2, true",
        "0, 0, 0, true",
        "1, 0, 0, true",
        "0.6, 0.3, 0.2, false",
        "0.6, 0.2, 0.2000001, false",
        "60, 20, 20, false"
    })
    void shares_shouldNotBeMoreThanTheWholePot(double five, double four, double three, boolean allowed) {
        final ThrowingCallable settings = () -> new LotterySettings(true, 50_000, 2_000, five, four, three, 200);

        if (allowed) {
            assertThatCode(settings).doesNotThrowAnyException();
        } else {
            assertThatThrownBy(settings).hasMessageContaining("the shares are over 1");
        }
    }

    @ParameterizedTest(name = "{0} for fewer, a ticket costs {1}: {2}")
    @CsvSource({"200, 2000, true", "2000, 2000, true", "2001, 2000, false"})
    void prizeOfFewer_shouldNotBeMoreThanATicketBrings(long prize, long price, boolean allowed) {
        final ThrowingCallable settings = () -> new LotterySettings(true, 50_000, price, 0.6, 0.2, 0.2, prize);

        if (allowed) {
            assertThatCode(settings).doesNotThrowAnyException();
        } else {
            assertThatThrownBy(settings).hasMessageContaining("l2nx.lottery.prize-of-fewer");
        }
    }
}
