/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.skill.effects;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.mechanics.siege.manor.Seed;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.random.RandomGenerator;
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
class SowTest {
    private static final int SOWER = 268_439_601;
    private static final int LEVEL = 60;

    @ParameterizedTest(name = "level {0} against " + LEVEL + ", alternative {1}, roll {2}: takes {3}")
    @CsvSource({
        "85, false, 0, true",
        "85, false, 1, false",
        "60, false, 89, true",
        "60, false, 90, false",
        "60, true, 19, true",
        "60, true, 20, false"
    })
    void onStart_shouldTakeWithAtLeastOnePercent(int levelOfThePlayer, boolean alternative, int roll, boolean takes) {
        final Player player = mock(Player.class);
        when(player.isPlayer()).thenReturn(true);
        when(player.asPlayer()).thenReturn(player);
        when(player.getObjectId()).thenReturn(SOWER);
        when(player.getLevel()).thenReturn(levelOfThePlayer);
        final Monster monster = monsterWith(alternative);

        try (FixedClockBinding _ = FixedClockBinding.bind(
                        new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)),
                        () -> alwaysRolling(roll));
                MockedStatic<ItemTransfers> transfers = mockStatic(ItemTransfers.class)) {
            transfers
                    .when(() -> ItemTransfers.take(any(), any(Player.class), anyInt(), anyLong(), any()))
                    .thenReturn(true);
            WorldLoopExtension.runInPass(() -> new Sow(new StatSet(Map.of("name", "Sow")), new StatSet())
                    .onStart(player, monster, mock(Skill.class)));
        }

        verify(monster, times(takes ? 1 : 0)).setSeeded(player);
    }

    private static Monster monsterWith(boolean alternative) {
        final Seed seed = mock(Seed.class);
        when(seed.getLevel()).thenReturn(LEVEL);
        when(seed.isAlternative()).thenReturn(alternative);
        final NpcTemplate template = mock(NpcTemplate.class);
        when(template.canBeSown()).thenReturn(true);
        final CreatureAI ai = mock(CreatureAI.class);
        final Monster monster = mock(Monster.class);
        when(monster.isMonster()).thenReturn(true);
        when(monster.asMonster()).thenReturn(monster);
        when(monster.getTemplate()).thenReturn(template);
        when(monster.getSeederId()).thenReturn(SOWER);
        when(monster.getSeed()).thenReturn(seed);
        when(monster.getLevel()).thenReturn(LEVEL);
        when(monster.getAI()).thenReturn(ai);
        return monster;
    }

    private static RandomGenerator alwaysRolling(int roll) {
        return new RandomGenerator() {
            @Override
            public long nextLong() {
                return 0;
            }

            @Override
            public int nextInt(int bound) {
                return bound == 100 ? roll : 0;
            }
        };
    }
}
