/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.WeaverOlf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.Items.Draw;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.OptionalInt;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class WeaverOlfTest {
    private static final int OLF_KANORE = 32_610;
    private static final int ROLL = 200;

    private final Items items = mock(Items.class);

    @ParameterizedTest(name = "drawn {0}: {1}")
    @CsvSource({
        "0, 13905",
        "1, 13905",
        "2, 13904",
        "10, 13904",
        "11, 13903",
        "40, 13903",
        "41, 13902",
        "100, 13902",
        "101, 0",
        "199, 0"
    })
    void pin_shouldBecomeWhatIsDrawn_orNothing(int drawn, int expected) {
        final RandomGenerator dice = new RandomGenerator() {
            @Override
            public long nextLong() {
                return 0;
            }

            @Override
            public int nextInt(int bound) {
                return bound == ROLL ? drawn : 0;
            }
        };
        final OptionalInt[] result = new OptionalInt[1];
        when(items.has(any(), anyInt())).thenReturn(true);
        when(items.exchangeForOneOf(any(), any(), any(), any())).thenAnswer(call -> {
            result[0] = call.<Supplier<OptionalInt>>getArgument(3).get();
            return new Draw(Exchanged.DONE, result[0]);
        });
        try (FixedClockBinding _ = FixedClockBinding.bind(
                        new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice);
                ScriptPlay play = new ScriptPlay(new WeaverOlf(items, mock(Speech.class)))) {
            play.click(play.player(), OLF_KANORE, "0_grade_pin");
        }

        assertThat(result[0].orElse(0)).isEqualTo(expected);
    }
}
