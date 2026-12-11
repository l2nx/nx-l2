/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.CharacterRaidPointRepository;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class RaidBossPointsManagerTest {
    private static final int BOSS_ID = 25_001;

    @Nested
    class GetList {
        @Test
        void getList_shouldReturnACopy_whenPointsAreAddedAfterwards() {
            final Player player = player();

            final Map<Integer, Integer> actual = WorldLoopExtension.callInPass(() -> {
                final RaidBossPointsManager manager = manager();
                manager.addPoints(player, BOSS_ID, 10);
                final Map<Integer, Integer> list = manager.getList(player);
                manager.addPoints(player, BOSS_ID, 5);
                return list;
            });

            assertThat(actual).containsExactly(Map.entry(BOSS_ID, 10));
        }

        @Test
        void getList_shouldBeReadOnly() {
            final Player player = player();

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(() -> {
                        final RaidBossPointsManager manager = manager();
                        manager.addPoints(player, BOSS_ID, 10);
                        manager.getList(player).put(BOSS_ID, 99);
                    }))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    private static RaidBossPointsManager manager() {
        final CharacterRaidPointRepository repository = mock(CharacterRaidPointRepository.class);
        when(repository.findAll()).thenReturn(Map.of());
        final RaidBossPointsManager manager = new RaidBossPointsManager(repository);
        manager.load();
        return manager;
    }

    private static Player player() {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(1_000_000);
        return player;
    }
}
