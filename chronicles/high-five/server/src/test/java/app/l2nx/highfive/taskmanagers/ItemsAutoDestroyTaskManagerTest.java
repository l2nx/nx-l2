/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.taskmanagers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.aggregate.UnheldRow;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.siege.MercTicketManager;
import app.l2nx.highfive.util.StatSet;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GeneralConfig")
class ItemsAutoDestroyTaskManagerTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private final int destroyedAfter = GeneralConfig.AUTODESTROY_ITEM_AFTER;
    private final int playersItemsDestroyedAfter = GeneralConfig.AUTODESTROY_PLAYER_ITEM_AFTER;
    private final boolean areThoseOfMonstersSaved = GeneralConfig.SAVE_DROPPED_ITEM;
    private final Set<Integer> protectedItems = GeneralConfig.LIST_PROTECTED_ITEMS;

    @BeforeEach
    void destroyAfterTenSeconds() {
        GeneralConfig.AUTODESTROY_ITEM_AFTER = 10;
        GeneralConfig.LIST_PROTECTED_ITEMS = Set.of();
    }

    @AfterEach
    void restoreTheSettings() {
        GeneralConfig.AUTODESTROY_ITEM_AFTER = destroyedAfter;
        GeneralConfig.AUTODESTROY_PLAYER_ITEM_AFTER = playersItemsDestroyedAfter;
        GeneralConfig.SAVE_DROPPED_ITEM = areThoseOfMonstersSaved;
        GeneralConfig.LIST_PROTECTED_ITEMS = protectedItems;
    }

    @Nested
    class Run {
        @Test
        void run_shouldDestroyWhatHasExpired_whenADestroyDropsAnother() {
            final ItemsAutoDestroyTaskManager manager = WorldLoopExtension.callInPass(ItemsAutoDestroyTaskManager::new);
            final GroundItem first = droppedLongAgo();
            final GroundItem second = droppedLongAgo();
            final GroundItem dropped = droppedLongAgo();
            when(first.decayMe()).thenAnswer(_ -> {
                when(dropped.droppedAt()).thenReturn(ClockBridge.wallMillis());
                manager.add(dropped);
                return true;
            });
            WorldLoopExtension.runInPass(() -> {
                manager.add(first);
                manager.add(second);
            });

            WorldLoopExtension.runInPass(manager::run);

            verify(first).decayMe();
            verify(second).decayMe();
            verify(dropped, never()).decayMe();

            WorldLoopExtension.passAfter(Duration.ofSeconds(2));
            WorldLoopExtension.runInPass(manager::run);

            verify(dropped).decayMe();
        }

        @Test
        void run_shouldLeaveTheItem_whenAutoDestroyHasBeenSwitchedOff() {
            final ItemsAutoDestroyTaskManager manager = WorldLoopExtension.callInPass(ItemsAutoDestroyTaskManager::new);
            final GroundItem ground = droppedLongAgo();
            WorldLoopExtension.runInPass(() -> manager.add(ground));
            GeneralConfig.AUTODESTROY_ITEM_AFTER = 0;

            WorldLoopExtension.runInPass(manager::run);

            verify(ground, never()).decayMe();
        }

        @Test
        void run_shouldNotTouchAnItem_whenItHasBeenTakenAway() {
            final ItemsAutoDestroyTaskManager manager = WorldLoopExtension.callInPass(ItemsAutoDestroyTaskManager::new);
            final GroundItem ground = droppedLongAgo();
            WorldLoopExtension.runInPass(() -> {
                manager.add(ground);
                manager.remove(ground);
            });

            WorldLoopExtension.runInPass(manager::run);

            verify(ground, never()).decayMe();
        }

        @Test
        void run_shouldGoOnSoonAfter_whenMoreHasRunOutThanGoesAtOnce() {
            final ItemsAutoDestroyTaskManager manager = WorldLoopExtension.callInPass(ItemsAutoDestroyTaskManager::new);
            final AtomicInteger destroyed = new AtomicInteger();
            WorldLoopExtension.runInPass(() -> {
                for (int i = 0; i < 201; i++) {
                    final GroundItem ground = droppedLongAgo();
                    when(ground.decayMe()).thenAnswer(_ -> destroyed.incrementAndGet() > 0);
                    manager.add(ground);
                }
            });

            WorldLoopExtension.passAfter(Duration.ofSeconds(5));
            assertThat(destroyed).hasValue(200);

            WorldLoopExtension.passAfter(Duration.ofMillis(50));
            assertThat(destroyed).hasValue(201);
        }

        /** Or portions pile up while a crowd has the time of the loop, and the loot of a boss waits behind them all. */
        @Test
        void run_shouldAskForTheNextPortion_onlyWhenThisOneHasVanished() {
            final ItemsAutoDestroyTaskManager manager = WorldLoopExtension.callInPass(ItemsAutoDestroyTaskManager::new);
            final AtomicInteger destroyed = new AtomicInteger();
            WorldLoopExtension.runInPass(() -> {
                for (int i = 0; i < 201; i++) {
                    final GroundItem ground = droppedLongAgo();
                    when(ground.decayMe()).thenAnswer(_ -> destroyed.incrementAndGet() > 0);
                    manager.add(ground);
                }
            });

            try (BusyMassWork crowd = new BusyMassWork()) {
                WorldLoopExtension.runInPass(manager::run);
                assertThat(destroyed).hasValue(0);
                crowd.end();
                assertThat(destroyed).hasValue(200);

                WorldLoopExtension.passAfter(Duration.ofMillis(50).minus(BusyMassWork.UNTIL_THE_END));
                assertThat(destroyed).hasValue(200);

                WorldLoopExtension.passAfter(BusyMassWork.UNTIL_THE_END);
                assertThat(destroyed).hasValue(201);
            }
        }

        /** Or the rows to delete pile up faster than the database deletes them. */
        @ParameterizedTest(name = "laid down by a player: {0}, those of monsters are saved: {1}, waits: {2}")
        @CsvSource({"true, false, true", "false, true, true", "false, false, false"})
        void run_shouldLetWhatHasARowLie_whileTheDatabaseIsBehind(
                boolean ofAPlayer, boolean monstersAreSaved, boolean waits) {
            GeneralConfig.AUTODESTROY_PLAYER_ITEM_AFTER = 10;
            GeneralConfig.SAVE_DROPPED_ITEM = monstersAreSaved;
            final ItemsAutoDestroyTaskManager manager = WorldLoopExtension.callInPass(ItemsAutoDestroyTaskManager::new);
            final GroundItem ground = droppedLongAgo();
            when(ground.isLaidDownByAPlayer()).thenReturn(ofAPlayer);

            WorldLoopExtension.runInPass(() -> {
                manager.add(ground);
                WorldPartition.writeBehind()
                        .link(
                                List.of(),
                                Stream.<UnheldRow>generate(UnsavedRow::new)
                                        .limit(1_000)
                                        .toList());
                manager.run();
            });
            verify(ground, times(waits ? 0 : 1)).decayMe();

            WorldLoopExtension.passAfter(Duration.ofMillis(50));
            verify(ground).decayMe();
        }

        @ParameterizedTest(name = "laid down by a player: {0}, vanishes after 11 s: {1}")
        @CsvSource({"true, false", "false, true"})
        void run_shouldGiveWhatAPlayerLaidDownATimeOfItsOwn(boolean ofAPlayer, boolean vanishes) {
            GeneralConfig.AUTODESTROY_PLAYER_ITEM_AFTER = 60;
            final ItemsAutoDestroyTaskManager manager = WorldLoopExtension.callInPass(ItemsAutoDestroyTaskManager::new);
            final GroundItem ground = droppedLongAgo();
            when(ground.item().getTemplate().getAutoDestroyTime()).thenReturn(0);
            when(ground.isLaidDownByAPlayer()).thenReturn(ofAPlayer);
            when(ground.droppedAt()).thenReturn(ClockBridge.wallMillis() - 11_000);
            WorldLoopExtension.runInPass(() -> manager.add(ground));

            WorldLoopExtension.runInPass(manager::run);

            verify(ground, times(vanishes ? 1 : 0)).decayMe();
        }

        /** Or a stop with many of them would wait for the deletion of them all. */
        @Test
        void run_shouldDestroyNothingMore_whenTheServerSavesForTheLastTime() {
            final ItemsAutoDestroyTaskManager manager = WorldLoopExtension.callInPass(ItemsAutoDestroyTaskManager::new);
            final GroundItem ground = droppedLongAgo();
            WorldLoopExtension.runInPass(() -> {
                manager.add(ground);
                WorldPartition.writeBehind().saveAll(() -> {});
            });

            WorldLoopExtension.passAfter(Duration.ofSeconds(5));

            verify(ground, never()).decayMe();
        }

        /** Taken and laid down again between two runs: another one that lies there, under the same handle. */
        @Test
        void run_shouldDestroyAnItemThatWasLaidDownAgain() {
            final ItemsAutoDestroyTaskManager manager = WorldLoopExtension.callInPass(ItemsAutoDestroyTaskManager::new);
            final AtomicReference<GroundItem> again = new AtomicReference<>();
            try (MockedStatic<MercTicketManager> tickets = mockStatic(MercTicketManager.class)) {
                tickets.when(MercTicketManager::getInstance).thenReturn(mock(MercTicketManager.class));
                WorldLoopExtension.runInPass(() -> {
                    World.init();
                    final Item item =
                            new Item(268_500_011, new EtcItem(new StatSet(Map.of("item_id", 20_000_091, "name", "x"))));
                    final GroundItem first = GroundItem.lay(item, null, 0, 0, 0);
                    manager.add(first);
                    first.pickUp(mock(Creature.class));
                    again.set(GroundItem.lay(item, null, 0, 0, 0));
                    manager.add(again.get());
                });
            }

            WorldLoopExtension.passAfter(Duration.ofSeconds(11));
            WorldLoopExtension.runInPass(manager::run);

            assertThat(WorldLoopExtension.callInPass(() -> again.get().isSpawned()))
                    .isFalse();
        }
    }

    private record UnsavedRow(UUID id) implements UnheldRow {
        private UnsavedRow() {
            this(UUID.randomUUID());
        }

        @Override
        public Write freeze(boolean reconcile) {
            return null;
        }
    }

    private static GroundItem droppedLongAgo() {
        final ItemTemplate template = mock(ItemTemplate.class);
        when(template.getAutoDestroyTime()).thenReturn(1000);
        final Item item = mock(Item.class);
        when(item.getTemplate()).thenReturn(template);
        final GroundItem ground = mock(GroundItem.class);
        when(ground.item()).thenReturn(item);
        when(ground.droppedAt()).thenReturn(1L);
        when(ground.isSpawned()).thenReturn(true);
        return ground;
    }
}
