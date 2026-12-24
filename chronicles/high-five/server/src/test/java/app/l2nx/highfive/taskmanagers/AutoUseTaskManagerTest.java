/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.taskmanagers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.autoplay.AutoPlayChoices;
import app.l2nx.highfive.config.custom.AutoPlayConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.AutoUseSettingsHolder;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.partition.WorldLoopExtension;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AutoUseTaskManagerTest {
    private static final int FIRST = 1_177;
    private static final int SECOND = 3;

    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    @Nested
    class AutoUseTask {
        @Test
        void run_shouldStopEveryOfflinePlayer_whenStoppingLeavesThePool() {
            final AutoUseTaskManager manager = WorldLoopExtension.callInPass(AutoUseTaskManager::new);
            final Player first = offline();
            final Player second = offline();
            WorldLoopExtension.runInPass(() -> {
                manager.startAutoUseTask(first);
                manager.startAutoUseTask(second);
            });

            WorldLoopExtension.passAfter(Duration.ofMillis(300));

            assertThat(WorldLoopExtension.callInPass(() -> List.of(
                            AutoPlayChoices.useOf(first).getNextSkillId(),
                            AutoPlayChoices.useOf(second).getNextSkillId())))
                    .as("the rotation begins anew")
                    .containsExactly(FIRST, FIRST);
        }
    }

    /** An item that is on its way in a mail may come back; one that is gone leaves the settings. */
    @Nested
    class ItemOfTheSettings {
        private static final int POTION = 1_060;

        private final boolean items = AutoPlayConfig.ENABLE_AUTO_ITEM;
        private final boolean potions = AutoPlayConfig.ENABLE_AUTO_POTION;
        private final Player player = mock(Player.class);
        private final PlayerInventory inventory = mock(PlayerInventory.class);

        @BeforeEach
        void aWoundedPlayer() {
            AutoPlayConfig.ENABLE_AUTO_ITEM = true;
            AutoPlayConfig.ENABLE_AUTO_POTION = true;
            when(player.isOnline()).thenReturn(true);
            when(player.getCurrentHpPercent()).thenReturn(10);
            when(player.getInventory()).thenReturn(inventory);
        }

        @AfterEach
        void restoreConfig() {
            AutoPlayConfig.ENABLE_AUTO_ITEM = items;
            AutoPlayConfig.ENABLE_AUTO_POTION = potions;
        }

        @ParameterizedTest(name = "on its way: {0}")
        @ValueSource(booleans = {true, false})
        void run_shouldForgetAnItem_onlyWhenNoneIsOnItsWayEither(boolean onItsWay) {
            when(inventory.holdsIncludingPending(POTION)).thenReturn(onItsWay);
            WorldLoopExtension.runInPass(() -> {
                final AutoUseSettingsHolder settings = AutoPlayChoices.useOf(player);
                settings.addAutoSupplyItem(POTION);
                settings.setAutoPotionItem(POTION);
                new AutoUseTaskManager().startAutoUseTask(player);
            });

            WorldLoopExtension.passAfter(Duration.ofMillis(300));

            final List<Integer> left = WorldLoopExtension.callInPass(() -> {
                final AutoUseSettingsHolder settings = AutoPlayChoices.useOf(player);
                final IntArrayList supplies = new IntArrayList();
                settings.collectAutoSupplyItems(supplies);
                return List.of(supplies.size(), settings.getAutoPotionItem());
            });
            assertThat(left).isEqualTo(onItsWay ? List.of(1, POTION) : List.of(0, 0));
        }
    }

    private static Player offline() {
        final Player player = mock(Player.class);
        WorldLoopExtension.runInPass(() -> {
            final AutoUseSettingsHolder settings = AutoPlayChoices.useOf(player);
            settings.addAutoSkill(FIRST);
            settings.addAutoSkill(SECOND);
            settings.incrementSkillOrder();
        });
        return player;
    }
}
