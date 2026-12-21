/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.instance.Defender;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class SiegeGuardAITest {
    @Nested
    class FirstThinkDelay {
        @Test
        void firstThinkDelay_shouldSpreadGuardsSpawnedTogetherOverTheWholePeriod() {
            final Defender guard = mock(Defender.class);

            final int[] actual = IntStream.range(0, SiegeGuardAI.THINK_PERIOD)
                    .map(i -> {
                        when(guard.getObjectId()).thenReturn(0x1000_0007 + i);
                        return (int) SiegeGuardAI.firstThinkDelay(guard);
                    })
                    .sorted()
                    .toArray();

            assertThat(actual)
                    .isEqualTo(
                            IntStream.rangeClosed(1, SiegeGuardAI.THINK_PERIOD).toArray());
        }
    }
}
