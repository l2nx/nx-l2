/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.taskmanagers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.status.PlayerStatus;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AutoPotionTaskManagerTest {
    private static final int GREATER_HEALING_POTION = 1539;

    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    @Nested
    class Run {
        @Test
        void run_shouldRemoveEveryDeadPlayer_whenTheWalkRemovesThem() {
            final AutoPotionTaskManager manager = WorldLoopExtension.callInPass(AutoPotionTaskManager::new);
            final Player first = dead();
            final Player second = dead();
            WorldLoopExtension.runInPass(() -> {
                manager.add(first);
                manager.add(second);
            });

            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                manager.run();
                return List.of(manager.hasPlayer(first), manager.hasPlayer(second));
            });

            assertThat(actual).containsExactly(false, false);
        }

        @Test
        void run_shouldSayOnceThatNoPotionIsLeft_untilThereWasOneAgain() {
            final AutoPotionTaskManager manager = WorldLoopExtension.callInPass(AutoPotionTaskManager::new);
            final Player player = mock(Player.class);
            final PlayerInventory bag = mock(PlayerInventory.class);
            when(player.isOnlineInt()).thenReturn(1);
            when(player.getStatus()).thenReturn(mock(PlayerStatus.class));
            when(player.getInventory()).thenReturn(bag);
            WorldLoopExtension.runInPass(() -> manager.add(player));

            runTwice(manager);
            verify(player).tell(ServerText.AUTO_POTION_EMPTY);

            final Item potion = mock(Item.class);
            when(potion.getCount()).thenReturn(1L);
            when(bag.getItemByItemId(GREATER_HEALING_POTION)).thenReturn(potion, (Item) null);
            runTwice(manager);
            runTwice(manager);
            verify(player, times(2)).tell(ServerText.AUTO_POTION_EMPTY);
        }

        private static void runTwice(AutoPotionTaskManager manager) {
            WorldLoopExtension.runInPass(() -> {
                manager.run();
                manager.run();
            });
        }
    }

    private static Player dead() {
        final Player player = mock(Player.class);
        when(player.isAlikeDead()).thenReturn(true);
        return player;
    }
}
