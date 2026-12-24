/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import java.time.LocalDateTime;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
class AdminCHSiegeTest {
    @ParameterizedTest
    @CsvSource({
        "05-01-2027;20:00, 2027-01-05T20:00",
        "5-1-2027;9:05, 2027-01-05T09:05",
        "31-03-2027;00:00, 2027-03-31T00:00",
        "29-02-2028;23:59, 2028-02-29T23:59",
        "31-12-2027;00:59, 2027-12-31T00:59"
    })
    void dateOf_shouldTakeEveryRealDate(String text, LocalDateTime expected) {
        assertThat(AdminCHSiege.dateOf(text))
                .isEqualTo(expected.atZone(ClockBridge.wallClock().getZone()).toInstant());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(
            strings = {
                "30-02-2027;20:00",
                "29-02-2027;20:00",
                "31-04-2027;20:00",
                "01-13-2027;20:00",
                "00-01-2027;20:00",
                "05-01-2027;24:00",
                "05-01-2027;20:60",
                "05-01-2027",
                "05-01;20:00",
                "tomorrow"
            })
    void dateOf_shouldRefuseWhatIsNoDate(String text) {
        assertThat(AdminCHSiege.dateOf(text)).isNull();
    }
}
