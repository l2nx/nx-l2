/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.taskmanagers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.item.PlayerInventoryHooksExtension;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.Replication;
import java.time.Duration;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ExtendWith({ClockBridgeExtension.class, PlayerInventoryHooksExtension.class})
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ItemManaTaskManagerTest {
    private static final int SHADOW_WEAPON = 20_000_050;

    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    @Nested
    class Run {
        @ParameterizedTest(name = "worn: {0}")
        @ValueSource(booleans = {true, false})
        void run_shouldDecreaseTheMana_whenTheOwnerIsInTheWorld(boolean worn, ManualGameClock clock) {
            final Item item = itemOf(mock(Player.class));
            when(item.isEquipped()).thenReturn(worn);

            runAMinuteLater(clock, item);

            verify(item).decreaseMana(true);
        }

        @Test
        void run_shouldWearTheItemEveryMinute_whenItWasTakenOffAndIsWornAgain(ManualGameClock clock) {
            withAShadowWeapon((manager, bag, weapon) -> {
                WorldLoopExtension.runInPass(() -> {
                    bag.showFirst();
                    bag.equipItem(weapon);
                    bag.unEquipItemInBodySlot(BodyPart.R_HAND);
                });
                aMinutePasses(clock, manager);

                WorldLoopExtension.runInPass(() -> bag.equipItem(weapon));
                aMinutePasses(clock, manager);
                aMinutePasses(clock, manager);

                assertThat(WorldLoopExtension.callInPass(weapon::getMana)).isEqualTo(100 - 3);
            });
        }

        /** The entry into the world starts what is worn by then. */
        @Test
        void run_shouldKeepTheMana_whenTheItemIsPutOnBeforeTheEntryIntoTheWorld(ManualGameClock clock) {
            withAShadowWeapon((manager, bag, weapon) -> {
                WorldLoopExtension.runInPass(() -> bag.equipItem(weapon));

                aMinutePasses(clock, manager);

                assertThat(WorldLoopExtension.callInPass(weapon::getMana)).isEqualTo(100);
            });
        }

        @Test
        void run_shouldKeepTheMana_whenTheOwnerHasLeftTheWorld(ManualGameClock clock) {
            final Player owner = mock(Player.class);
            when(owner.hasLeftWorld()).thenReturn(true);
            final Item item = itemOf(owner);

            runAMinuteLater(clock, item);

            verify(item, never()).decreaseMana(anyBoolean());
        }

        @Test
        void run_shouldConsumeAgainAMinuteLater_whenDecreasingTheManaSchedulesTheItemAgain(ManualGameClock clock) {
            final ItemManaTaskManager manager = WorldLoopExtension.callInPass(ItemManaTaskManager::new);
            final Item first = itemOf(mock(Player.class));
            final Item second = itemOf(mock(Player.class));
            doAnswer(_ -> {
                        manager.add(first);
                        return null;
                    })
                    .when(first)
                    .decreaseMana(anyBoolean());
            WorldLoopExtension.runInPass(() -> {
                manager.add(first);
                manager.add(second);
            });
            clock.advance(Duration.ofSeconds(61));
            WorldLoopExtension.runInPass(manager::run);
            clock.advance(Duration.ofSeconds(61));

            WorldLoopExtension.runInPass(manager::run);

            verify(first, times(2)).decreaseMana(anyBoolean());
            verify(second).decreaseMana(anyBoolean());
        }
    }

    private static void withAShadowWeapon(Wearing wearing) {
        final ItemManaTaskManager manager = WorldLoopExtension.callInPass(ItemManaTaskManager::new);
        try (HeldItems held = new HeldItems();
                MockedStatic<World> world = mockStatic(World.class, CALLS_REAL_METHODS);
                MockedStatic<Replication> _ = mockStatic(Replication.class);
                MockedStatic<ItemManaTaskManager> managers = mockStatic(ItemManaTaskManager.class)) {
            managers.when(ItemManaTaskManager::getInstance).thenReturn(manager);
            final Player owner = held.player(80, 20, 1_000);
            world.when(() -> World.getPlayer(owner.getObjectId())).thenReturn(owner);
            final PlayerInventory bag = owner.getInventory();
            final Item weapon = WorldLoopExtension.callInPass(
                    () -> held.hold(bag, held.weapon(SHADOW_WEAPON, "bodypart", "rhand", "duration", 100), 1));

            wearing.accept(manager, bag, weapon);
        }
    }

    private interface Wearing {
        void accept(ItemManaTaskManager manager, PlayerInventory bag, Item weapon);
    }

    private static Item itemOf(Player owner) {
        final Item item = mock(Item.class);
        when(item.getOwner()).thenReturn(owner);
        return item;
    }

    private static void runAMinuteLater(ManualGameClock clock, Item item) {
        final ItemManaTaskManager manager = WorldLoopExtension.callInPass(ItemManaTaskManager::new);
        WorldLoopExtension.runInPass(() -> manager.add(item));
        aMinutePasses(clock, manager);
    }

    private static void aMinutePasses(ManualGameClock clock, ItemManaTaskManager manager) {
        clock.advance(Duration.ofSeconds(61));
        WorldLoopExtension.runInPass(manager::run);
    }
}
