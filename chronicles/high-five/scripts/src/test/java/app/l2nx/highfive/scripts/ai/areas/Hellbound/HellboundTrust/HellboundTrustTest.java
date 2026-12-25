/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.HellboundTrust;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.hellbound.HellboundLevelChanged;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.areas.Hellbound.HellboundTrust.TrustPoints.Points;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class HellboundTrustTest {
    private static final int DEREK = 18_465;
    private static final int WATCHMAN = 22_320;
    private static final int SLAVE = 22_322;

    private final Hellbound hellbound = mock(Hellbound.class);
    private final Speech speech = mock(Speech.class);

    @ParameterizedTest(name = "level {0}, trust {1}, counts above {2}: {3}")
    @CsvSource({
        "1, 500, 0, false",
        "2, 500, 0, true",
        "4, 500, 0, true",
        "5, 500, 0, false",
        "3, 0, 0, true",
        "3, 100, 100, false",
        "3, 101, 100, true"
    })
    void kill_shouldCount_atItsLevelsAndAboveItsLeastTrust(int level, long trust, int least, boolean counts) {
        assertThat(new Points(-10, 2, 4, least).countAt(level, trust)).isEqualTo(counts);
    }

    @Test
    void trust_shouldChange_byThePointsOfTheFile() {
        when(hellbound.level()).thenReturn(1);
        when(hellbound.trust()).thenReturn(100_021L);
        try (ScriptPlay play = play()) {
            play.kill(play.player(), WATCHMAN);
            play.kill(play.player(), SLAVE);
        }

        verify(hellbound).addTrust(1);
        verify(hellbound).addTrust(-10);
    }

    @ParameterizedTest(name = "level {0}: {1}")
    @CsvSource({"3, 0", "4, 1", "5, 0"})
    void derek_shouldRaiseTheLevel_onlyFromTheFourth(int level, int times) {
        when(hellbound.level()).thenReturn(level);
        try (ScriptPlay play = play()) {
            play.kill(play.player(), DEREK);
        }

        verify(hellbound, times(times)).setLevel(5);
    }

    @Test
    void level_shouldBeAnnounced_butNotTheOpeningOfTheIsland() {
        try (ScriptPlay play = play()) {
            play.happens(new HellboundLevelChanged(0, 1));
            verify(speech, never()).announce(any());

            play.happens(new HellboundLevelChanged(1, 2));
            verify(speech).announce(any());
        }
        verify(hellbound, never()).setLevel(anyInt());
        verify(hellbound, never()).addTrust(anyLong());
    }

    private ScriptPlay play() {
        return new ScriptPlay(new HellboundTrust(hellbound, speech));
    }
}
