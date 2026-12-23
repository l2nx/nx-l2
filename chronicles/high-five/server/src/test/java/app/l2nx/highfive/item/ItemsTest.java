/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.ints.IntList;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ItemsTest {
    private static final int RING_ID = 20_000_055;
    private static final int HERB_ID = 20_000_056;
    private static final int TROPHY_ID = 20_000_057;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final EtcItem ring = new EtcItem(new StatSet(Map.of("item_id", RING_ID, "name", "Ring")));
    private final Player player = mock(Player.class);
    private final PlayerInventory inventory = new PlayerInventory(player);
    private final Items items = new Items();
    private final ClientPort port = mock(ClientPort.class);
    private MockedStatic<ItemData> itemData;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        new IdManager(registry);
        new ItemManager(mock(ItemRepository.class), registry, mock(WorldMail.class), mock(BackgroundQueries.class));

        final Field field = Player.class.getDeclaredField("inventory");
        field.setAccessible(true);
        field.set(player, inventory);
        when(player.getInventory()).thenReturn(inventory);
        itemData = mockStatic(ItemData.class);
        final ItemData templates = mock(ItemData.class);
        when(templates.getTemplate(RING_ID)).thenReturn(ring);
        when(templates.getTemplate(HERB_ID))
                .thenReturn(new EtcItem(new StatSet(Map.of("item_id", HERB_ID, "name", "Herb", "is_stackable", true))));
        when(templates.getTemplate(TROPHY_ID))
                .thenReturn(new EtcItem(new StatSet(
                        Map.of("item_id", TROPHY_ID, "name", "Trophy", "is_stackable", true, "is_questitem", true))));
        itemData.when(ItemData::getInstance).thenReturn(templates);
        when(player.getPort()).thenReturn(port);
    }

    @AfterEach
    void tearDown() {
        itemData.close();
    }

    @Nested
    class Give {
        @Test
        void give_shouldTellThePlayerWhatTheyEarned() {
            WorldLoopExtension.runInPass(() -> {
                items.give(player, HERB_ID, 1);
                items.give(player, HERB_ID, 2);
            });

            final MessageParam name = new MessageParam.ItemTemplate(HERB_ID);
            verify(port).emit(MessageShown.of(MessageKey.ITEM_EARNED, name));
            verify(port).emit(MessageShown.of(MessageKey.ITEMS_EARNED, name, new MessageParam.Numeric(2)));
        }

        @Test
        void give_shouldDoNothing_whenThereIsNothingToGive() {
            assertThat(WorldLoopExtension.<Item>callInPass(() -> items.give(player, RING_ID, 0)))
                    .isNull();
            verifyNoInteractions(port);
        }
    }

    @Nested
    class Reward {
        private final float rate = RatesConfig.RATE_QUEST_REWARD;

        @AfterEach
        void restoreRate() {
            RatesConfig.RATE_QUEST_REWARD = rate;
        }

        @Test
        void reward_shouldApplyTheRateOfRewards() {
            RatesConfig.RATE_QUEST_REWARD = 3;

            final long actual = WorldLoopExtension.callInPass(() -> {
                items.reward(player, HERB_ID, 2);
                return items.count(player, HERB_ID);
            });

            assertThat(actual).isEqualTo(6);
        }

        @Test
        void reward_shouldSayNothing_whenTheRateLeavesNothing() {
            RatesConfig.RATE_QUEST_REWARD = 0.4f;

            WorldLoopExtension.runInPass(() -> {
                held();
                items.reward(player, RING_ID, 1);
            });

            verifyNoInteractions(port);
        }
    }

    @Nested
    class Collect {
        private final float rate = RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER;

        @BeforeEach
        void setRate() {
            RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = 3;
            when(player.getInventoryLimit()).thenReturn(80);
            when(player.getQuestInventoryLimit()).thenReturn(80);
        }

        @AfterEach
        void restoreRate() {
            RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = rate;
        }

        @Test
        void collect_shouldApplyTheRate_andStopAtTheLimit() {
            WorldLoopExtension.runInPass(() -> {
                assertThat(items.collect(player, null, HERB_ID, 1, 5)).isFalse();
                assertThat(items.count(player, HERB_ID)).isEqualTo(3);
                verify(port).emit(new SoundPlayed("ItemSound.quest_itemget"));

                assertThat(items.collect(player, null, HERB_ID, 1, 5)).isTrue();
                assertThat(items.count(player, HERB_ID)).isEqualTo(5);
                verify(port).emit(new SoundPlayed("ItemSound.quest_middle"));

                assertThat(items.collect(player, null, HERB_ID, 1, 5)).isTrue();
                assertThat(items.count(player, HERB_ID)).isEqualTo(5);
            });
        }

        @Test
        void collect_shouldApplyTheRate_whereAGiftComesAsWritten() {
            WorldLoopExtension.runInPass(() -> {
                items.collect(player, TROPHY_ID, 2);
                assertThat(items.count(player, TROPHY_ID)).isEqualTo(6);

                items.give(player, TROPHY_ID, 2);
                assertThat(items.count(player, TROPHY_ID)).isEqualTo(8);
            });
        }

        @Test
        void collect_shouldGiveNothing_whenTheChanceIsNone() {
            WorldLoopExtension.runInPass(() -> {
                assertThat(items.collect(player, null, HERB_ID, 1, 1, 0, -1, true))
                        .isFalse();
                assertThat(items.count(player, HERB_ID)).isZero();
            });
        }

        @Test
        void collect_shouldGiveNothing_whenTheBagIsFull() {
            when(player.getInventoryLimit()).thenReturn(0);
            when(player.getQuestInventoryLimit()).thenReturn(0);

            WorldLoopExtension.runInPass(() -> {
                assertThat(items.collect(player, null, HERB_ID, 1, 1)).isFalse();
                assertThat(items.count(player, HERB_ID)).isZero();
            });
            verifyNoInteractions(port);
        }
    }

    @Nested
    class Take {
        @Test
        void take_shouldTakeTheFreeItems_whenAnotherIsPending() {
            final Item[] pending = new Item[1];
            final boolean[] taken = new boolean[1];
            final List<Item> actual = WorldLoopExtension.callInPass(() -> {
                pending[0] = held();
                held();
                held();
                final IntList handle = IntList.of(pending[0].getObjectId());
                WorldPartition.pendingItems().reserve(handle);
                try {
                    taken[0] = items.take(player, RING_ID, 2);
                } finally {
                    WorldPartition.pendingItems().release(handle);
                }
                return inventory.getItems();
            });

            assertThat(taken[0]).isTrue();
            assertThat(actual).containsExactly(pending[0]);
        }

        @Test
        void take_shouldTakeNothing_whenOnlyAPendingItemCouldCompleteTheAmount() {
            final Item[] held = new Item[2];
            final boolean[] taken = new boolean[1];
            final List<Item> actual = WorldLoopExtension.callInPass(() -> {
                held[0] = held();
                held[1] = held();
                final IntList handle = IntList.of(held[0].getObjectId());
                WorldPartition.pendingItems().reserve(handle);
                try {
                    taken[0] = items.take(player, RING_ID, 2);
                } finally {
                    WorldPartition.pendingItems().release(handle);
                }
                return inventory.getItems();
            });

            assertThat(taken[0]).isFalse();
            assertThat(actual).containsExactly(held);
        }

        @Test
        void take_shouldTakeTheUnequippedInstance_whenAWornOneIsHeldToo() {
            final Item[] worn = new Item[1];
            final List<Item> actual = WorldLoopExtension.callInPass(() -> {
                worn[0] = worn(held());
                held();
                items.take(player, RING_ID, 1);
                return inventory.getItems();
            });

            assertThat(actual).containsExactly(worn[0]);
        }

        @Test
        void take_shouldTakeTheWornInstanceToo_whenTheUnequippedOnesFallShort() {
            final boolean[] taken = new boolean[1];
            final List<Item> actual = WorldLoopExtension.callInPass(() -> {
                worn(held());
                held();
                taken[0] = items.take(player, RING_ID, 2);
                return inventory.getItems();
            });

            assertThat(taken[0]).isTrue();
            assertThat(actual).isEmpty();
        }
    }

    @Nested
    class TakeAList {
        @Test
        void take_shouldTakeNothing_whenTheListNamesATemplateTwiceBeyondWhatIsHeld() {
            final Item[] held = new Item[3];
            final boolean[] taken = new boolean[1];
            final List<Item> actual = WorldLoopExtension.callInPass(() -> {
                for (int i = 0; i < held.length; i++) {
                    held[i] = held();
                }
                taken[0] = items.take(player, List.of(new ItemHolder(RING_ID, 2), new ItemHolder(RING_ID, 2)));
                return inventory.getItems();
            });

            assertThat(taken[0]).isFalse();
            assertThat(actual).containsExactly(held);
        }

        @Test
        void take_shouldTakeEveryListedCount_whenTheItemsCoverThem() {
            final Item[] kept = new Item[1];
            final boolean[] taken = new boolean[1];
            final List<Item> actual = WorldLoopExtension.callInPass(() -> {
                held();
                held();
                kept[0] = held();
                taken[0] = items.take(player, List.of(new ItemHolder(RING_ID, 1), new ItemHolder(RING_ID, 1)));
                return inventory.getItems();
            });

            assertThat(taken[0]).isTrue();
            assertThat(actual).containsExactly(kept[0]);
        }
    }

    private Item held() {
        final Item item = new Item(registry.allocateTransient(), ring);
        inventory.addItem(ItemProcessType.NONE, item, null, null);
        return item;
    }

    private static Item worn(Item item) {
        item.setItemLocation(ItemLocation.PAPERDOLL, Inventory.PAPERDOLL_RFINGER, false);
        return item;
    }
}
