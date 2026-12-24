/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.taskmanagers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.item.model.ItemRow;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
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
@ExtendWith(ClockBridgeExtension.class)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ItemLifeTimeTaskManagerTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    /** An item of an hour. */
    @Nested
    class Restore {
        private static final int RUNE = 20_741;

        private final HeldItems items = new HeldItems();
        private final ItemLifeTimeTaskManager manager = mock(ItemLifeTimeTaskManager.class);

        @AfterEach
        void close() {
            items.close();
        }

        /** Also when it is over: the item is in no container yet that it could be taken from. */
        @ParameterizedTest(name = "{0} minutes left")
        @ValueSource(ints = {5, -5})
        void restore_shouldEndTheItemAtItsStoredTime(int minutes) {
            final EtcItem rune = items.template(RUNE, "time", 60);

            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<ItemLifeTimeTaskManager> bridge = mockStatic(ItemLifeTimeTaskManager.class)) {
                    bridge.when(ItemLifeTimeTaskManager::getInstance).thenReturn(manager);
                    final Instant end =
                            Instant.ofEpochMilli(ClockBridge.wallMillis()).plus(Duration.ofMinutes(minutes));
                    final ItemRow stored = ItemRow.builder()
                            .itemTemplateId(rune.getId())
                            .count(1)
                            .location(ItemLocation.INVENTORY)
                            .mana(-1)
                            .expiresAt(end)
                            .build();

                    final Item item = Item.restore(1, stored, 1);

                    verify(manager).add(item, end.toEpochMilli());
                    verifyNoMoreInteractions(manager);
                    assertThat(item.getTime()).isEqualTo(end.toEpochMilli());
                }
            });
        }

        @Test
        void item_shouldEndAfterTheTimeOfItsKind_whenItIsNew() {
            final EtcItem rune = items.template(RUNE, "time", 60);

            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<ItemLifeTimeTaskManager> bridge = mockStatic(ItemLifeTimeTaskManager.class)) {
                    bridge.when(ItemLifeTimeTaskManager::getInstance).thenReturn(manager);

                    final Item item = new Item(1, rune);

                    verify(manager)
                            .add(
                                    item,
                                    ClockBridge.wallMillis()
                                            + Duration.ofHours(1).toMillis());
                }
            });
        }
    }

    @Nested
    class Run {
        @Test
        void run_shouldSkipAnItem_whenAnEarlierEndOfLifeRemovesIt() {
            final ItemLifeTimeTaskManager manager = WorldLoopExtension.callInPass(ItemLifeTimeTaskManager::new);
            final Item first = mock(Item.class);
            final Item second = mock(Item.class);
            doAnswer(_ -> {
                        manager.remove(second);
                        return true;
                    })
                    .when(first)
                    .endOfLife();
            WorldLoopExtension.runInPass(() -> {
                manager.add(first, 0);
                manager.add(second, 0);
            });

            WorldLoopExtension.runInPass(manager::run);

            verify(first).endOfLife();
            verify(second, never()).endOfLife();
        }
    }
}
