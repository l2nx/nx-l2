/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

class HiddenDepositsTest {
    private static final Duration WITHIN = Duration.ofSeconds(4);

    private final HiddenDeposits deposits = new HiddenDeposits();

    @Test
    void unexplained_shouldBeEmpty_whenEachFeeHasItsDeposit() {
        deposits.add(at(10, 12), WITHIN);

        assertThat(deposits.unexplained(at(13, 16))).isEmpty();
    }

    @Test
    void unexplained_shouldTellOfAFee_whoseDepositsAreOfAnotherTime() {
        deposits.add(at(10, 30, 50), WITHIN);

        assertThat(deposits.unexplained(at(9, 15, 31))).isEqualTo(at(9, 15));
    }

    @Test
    void unexplained_shouldTellOfTheSecondFee_ofOneDeposit() {
        deposits.add(at(10), WITHIN);

        assertThat(deposits.unexplained(at(11, 11))).isEqualTo(at(11));
    }

    private static List<Instant> at(long... seconds) {
        return LongStream.of(seconds).mapToObj(Instant::ofEpochSecond).toList();
    }
}
