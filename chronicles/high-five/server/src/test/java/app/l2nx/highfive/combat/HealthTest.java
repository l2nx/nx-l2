/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.stat.StatChanges;
import app.l2nx.highfive.entity.actor.status.CreatureStatus;
import app.l2nx.highfive.partition.WorldLoopExtension;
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
class HealthTest {
    private final Player player = creature(Player.class);

    private static <T extends Creature> T creature(Class<T> type) {
        final T creature = StandIns.withVitals(mock(type));
        when(creature.isPlayer()).thenReturn(type == Player.class);
        when(creature.getMaxHp()).thenReturn(100);
        when(creature.getMaxMp()).thenReturn(50);
        when(creature.getMaxCp()).thenReturn(30);
        return creature;
    }

    @ParameterizedTest(name = "{0} by {1}: {2}, told {3}, still lacks some {4}")
    @CsvSource({
        "40, 20, 60, 1, true",
        "40, 500, 100, 1, false",
        "40, -500, 0, 1, true",
        "40, 0, 40, 0, true",
        "40.5, 0, 40.5, 0, true"
    })
    void giveHp_shouldTellOfAChange_andLetTheRestGrowBack(
            double before, double by, double after, int told, boolean lacks) {
        WorldLoopExtension.runInPass(() -> {
            player.vitals().setHp(before, 100);

            Health.giveHp(player, by);

            assertThat(player.vitals().hp()).isEqualTo(after);
        });
        verify(player, times(told)).broadcastStatusUpdate();
        verify(player.getStatus()).regenerate(CreatureStatus.REGEN_HP, lacks);
    }

    @Test
    void fill_shouldGiveCpToPlayersOnly() {
        final Monster monster = creature(Monster.class);
        WorldLoopExtension.runInPass(() -> {
            Health.fill(player);
            Health.fill(monster);

            assertThat(player.vitals().hp()).isEqualTo(100);
            assertThat(player.vitals().mp()).isEqualTo(50);
            assertThat(player.vitals().cp()).isEqualTo(30);
            assertThat(monster.vitals().hp()).isEqualTo(100);
            assertThat(monster.vitals().cp()).isZero();
        });
    }

    @Test
    void fill_shouldLeaveTheDeadAlone() {
        WorldLoopExtension.runInPass(() -> {
            player.vitals().setDead(true);

            Health.fill(player);

            assertThat(player.vitals().hp()).isZero();
        });
        verify(player, never()).broadcastStatusUpdate();
    }

    @Test
    void followMaximum_shouldAskAgainForStatsThatDependOnTheShareOfHealth_whenTheHealthStaysTheSame() {
        final Monster monster = creature(Monster.class);
        try (MockedStatic<StatChanges> changes = mockStatic(StatChanges.class)) {
            WorldLoopExtension.runInPass(() -> {
                monster.vitals().setHp(61, 100);
                monster.vitals().setMp(50, 50);

                new CreatureStatus(monster).followMaximum();
            });
            changes.verify(() -> StatChanges.hpChanged(any()));
        }
    }
}
