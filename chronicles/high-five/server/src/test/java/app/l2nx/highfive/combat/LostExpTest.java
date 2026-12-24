/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.data.xml.ExperienceLossData;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerevent.EventPlayers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class LostExpTest {
    private static final byte HIGHEST_LEVEL = 85;

    private final Player player = WorldTestObjects.player(1);
    private final PlayerStat stat = mock(PlayerStat.class);

    @BeforeEach
    void setUp() {
        when(player.getStat()).thenReturn(stat);
        when(player.getExp()).thenReturn(50_000L);
        // Every level takes 1,000 more than the one before.
        when(stat.getExpForLevel(anyInt())).thenAnswer(call -> {
            final long level = call.<Integer>getArgument(0);
            return level * (level + 1) / 2 * 1_000;
        });
    }

    private void die(int level, double percent, boolean atWar) {
        final ExperienceData levels = mock(ExperienceData.class);
        final ExperienceLossData losses = mock(ExperienceLossData.class);
        when(player.getLevel()).thenReturn(level);
        when(levels.getMaxLevel()).thenReturn(HIGHEST_LEVEL);
        when(losses.getPercentLost(level)).thenReturn(percent);
        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<ExperienceData> experience = mockStatic(ExperienceData.class);
                    MockedStatic<ExperienceLossData> loss = mockStatic(ExperienceLossData.class)) {
                experience.when(ExperienceData::getInstance).thenReturn(levels);
                loss.when(ExperienceLossData::getInstance).thenReturn(losses);
                LostExp.take(player, null, atWar);
            }
        });
    }

    @ParameterizedTest(name = "level {0}, {1} percent, at war {2}: {3}")
    @CsvSource({"40, 4, false, 1640", "40, 25, false, 4100", "40, 4, true, 410", "85, 4, false, 3400"})
    void take_shouldCostAPartOfTheLevel_atMostATenth_andAQuarterOfItInAWar(
            int level, double percent, boolean atWar, long expected) {
        die(level, percent, atWar);

        verify(stat).removeExp(expected);
    }

    @Test
    void take_shouldCostNothing_onAnEvent() {
        WorldLoopExtension.runInPass(() -> EventPlayers.enter(player));

        die(40, 4, false);

        verify(stat).removeExp(0);
    }

    @Test
    void giveBack_shouldGiveThePercentOfWhatTheLastDeathHasCost_onceOnly() {
        die(40, 4, false);
        when(player.getExp()).thenReturn(48_360L);

        final long lost = WorldLoopExtension.callInPass(() -> {
            final long before = LostExp.of(player);
            LostExp.giveBack(player, 50);
            LostExp.giveBack(player, 50);
            return before;
        });

        assertThat(lost).isEqualTo(1_640);
        verify(stat, times(1)).addExp(anyLong());
        verify(stat).addExp(820);
    }
}
