/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class TalismansTest {
    private static final int WHITE_DARKNESS = 10419;
    private static final int WHITE_FIRE = 10421;

    @Test
    void lastOfTheCommon_shouldComeOnlyInACastle() {
        final RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextInt(100)).thenReturn(99);
        when(random.nextInt(46)).thenReturn(42);

        try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class)) {
            clock.when(ClockBridge::random).thenReturn(random);

            assertThat(Talismans.drawInACastle()).isEqualTo(WHITE_DARKNESS);
            assertThat(Talismans.drawInAFortress()).isEqualTo(WHITE_FIRE);
        }
    }
}
