/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.ChampionSettings;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.handler.ItemHandler;
import app.l2nx.highfive.item.Items.Draw;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pet.PetInventory;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.ints.IntList;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("GameSettings.CHAMPION")
@ResourceLock("GameSettings.RATES")
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ITEM")
class ItemsTest {
    private static final int RING_ID = 20_000_055;
    private static final int HERB_ID = 20_000_056;
    private static final int TROPHY_ID = 20_000_057;
    private static final int GOODS_ID = 20_000_058;
    private static final int UNKNOWN_ID = 20_000_059;
    private static final EtcItem ADENA =
            new EtcItem(new StatSet(Map.of("item_id", Inventory.ADENA_ID, "name", "Adena", "is_stackable", true)));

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
        void give_shouldPutTheAttributeIn() {
            WorldLoopExtension.runInPass(() -> {
                items.give(player, RING_ID, new Elementals(Elementals.FIRE, 10));

                assertThat(inventory.getItemByItemId(RING_ID).getElementals())
                        .extracting(Elementals::getElement, Elementals::getValue)
                        .containsExactly(tuple(Elementals.FIRE, 10));
            });
        }

        @Test
        void giveEnchanted_shouldGiveOneWithTheLevel() {
            WorldLoopExtension.runInPass(() -> {
                final Item given = items.giveEnchanted(player, RING_ID, 7);

                assertThat(given).isSameAs(inventory.getItemByItemId(RING_ID));
                assertThat(given.getEnchantLevel()).isEqualTo(7);
                assertThat(items.count(player, RING_ID)).isEqualTo(1);
            });

            verify(port).emit(MessageShown.of(MessageKey.ITEM_EARNED, new MessageParam.ItemTemplate(RING_ID)));
        }

        @Test
        void giveEnchanted_shouldGiveNothing_whenThereIsNoSuchItem() {
            assertThat(WorldLoopExtension.<Item>callInPass(() -> items.giveEnchanted(player, UNKNOWN_ID, 7)))
                    .isNull();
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
        private final ChangedSetting<RatesSettings> rateSettings = ChangedSetting.of(GameSettings.RATES, new String[0]);

        @AfterEach
        void restoreRate() {
            rateSettings.close();
        }

        @Test
        void reward_shouldApplyTheRateOfRewards() {
            rateSettings.to("quest.reward=3");

            final long actual = WorldLoopExtension.callInPass(() -> {
                items.reward(player, HERB_ID, 2);
                return items.count(player, HERB_ID);
            });

            assertThat(actual).isEqualTo(6);
        }

        @Test
        void reward_shouldSayNothing_whenTheRateLeavesNothing() {
            rateSettings.to("quest.reward=0.4");

            WorldLoopExtension.runInPass(() -> {
                held();
                items.reward(player, RING_ID, 1);
            });

            verifyNoInteractions(port);
        }
    }

    /** One rate for each kind of goods, when the server asks for it. */
    @Nested
    class RewardByKind {
        private final ChangedSetting<RatesSettings> rateSettings = ChangedSetting.of(GameSettings.RATES, new String[0]);
        private final ChangedSetting<ItemSettings> maxAdena = ChangedSetting.of(GameSettings.ITEM, "max-adena=1000");

        @BeforeEach
        void setRates() {
            rateSettings.to(
                    "quest.by-kind=true",
                    "quest.adena=2",
                    "quest.potion=3",
                    "quest.scroll=4",
                    "quest.recipe=5",
                    "quest.material=6",
                    "quest.reward=7");
        }

        @AfterEach
        void restoreRates() {
            maxAdena.close();
            rateSettings.close();
        }

        @ParameterizedTest(name = "{0}: {1} for 10")
        @CsvSource({
            "POTION,30",
            "SCRL_ENCHANT_WP,40",
            "SCRL_ENCHANT_AM,40",
            "SCROLL,40",
            "RECIPE,50",
            "MATERIAL,60",
            "ARROW,70"
        })
        void reward_shouldApplyTheRateOfTheKind(String kind, long expected) {
            knows(new EtcItem(new StatSet(
                    Map.of("item_id", GOODS_ID, "name", "Goods", "is_stackable", true, "etcitem_type", kind))));

            assertThat(rewarded(GOODS_ID)).isEqualTo(expected);
        }

        @Test
        void reward_shouldGiveWeaponsAsWritten() {
            knows(new Weapon(new StatSet(Map.of("item_id", GOODS_ID, "name", "Sword", "is_stackable", true))));

            assertThat(rewarded(GOODS_ID)).isEqualTo(10);
        }

        /** With or without a rate for each kind. */
        @ParameterizedTest(name = "a rate for each kind: {0}")
        @ValueSource(booleans = {true, false})
        void rewardAdena_shouldApplyTheRateOfAdena(boolean asked) {
            rateSettings.to("quest.adena=2", "quest.by-kind=" + asked);
            knows(ADENA);

            assertThat(rewarded(Inventory.ADENA_ID)).isEqualTo(20);
        }

        private long rewarded(int id) {
            return WorldLoopExtension.callInPass(() -> {
                items.reward(player, id, 10);
                return items.count(player, id);
            });
        }
    }

    @Nested
    class CollectFromAChampion {
        private final ChangedSetting<RatesSettings> rateSettings = ChangedSetting.of(GameSettings.RATES, new String[0]);
        private final ChangedSetting<ItemSettings> maxAdena = ChangedSetting.of(GameSettings.ITEM, "max-adena=1000");
        private final ChangedSetting<ChampionSettings> champions = ChangedSetting.of(
                GameSettings.CHAMPION,
                "enabled=true",
                "rewards.drop-amount=2",
                "rewards.drop-chance=1",
                "rewards.adena-amount=5",
                "rewards.adena-chance=1");
        private final Npc monster = mock(Npc.class);

        @BeforeEach
        void setUp() {
            when(player.getInventoryLimit()).thenReturn(80);
            when(monster.isChampion()).thenReturn(true);
            knows(ADENA);
        }

        @AfterEach
        void restore() {
            rateSettings.close();
            maxAdena.close();
            champions.close();
        }

        @Test
        void collect_shouldMultiplyItemsAndAdenaByTheirOwnAmount() {
            assertThat(collected(HERB_ID, 1)).isEqualTo(6);
            assertThat(collected(Inventory.ADENA_ID, 1)).isEqualTo(15);
        }

        @Test
        void collect_shouldRaiseAChanceThatWouldNeverCome() {
            champions.to("enabled=true", "rewards.drop-amount=2", "rewards.drop-chance=2000000");

            assertThat(collected(HERB_ID, 0.000_001)).isEqualTo(6);
        }

        @Test
        void collect_shouldGiveAsWritten_whenTheMonsterIsNoChampion() {
            when(monster.isChampion()).thenReturn(false);

            assertThat(collected(HERB_ID, 1)).isEqualTo(3);
        }

        private long collected(int id, double likely) {
            return WorldLoopExtension.callInPass(() -> {
                items.collect(player, monster, id, 3, 3, 0, likely, true);
                return items.count(player, id);
            });
        }
    }

    @Nested
    class Collect {
        private final ChangedSetting<RatesSettings> rateSettings = ChangedSetting.of(GameSettings.RATES, new String[0]);

        @BeforeEach
        void setRate() {
            rateSettings.to("quest.item-drop=3");
            when(player.getInventoryLimit()).thenReturn(80);
            when(player.getQuestInventoryLimit()).thenReturn(80);
        }

        @AfterEach
        void restoreRate() {
            rateSettings.close();
        }

        @Test
        void collect_shouldApplyTheRate_andStopAtTheLimit() {
            WorldLoopExtension.runInPass(() -> {
                assertThat(items.collect(player, null, TROPHY_ID, 1, 5)).isFalse();
                assertThat(items.count(player, TROPHY_ID)).isEqualTo(3);
                verify(port).emit(new SoundPlayed("ItemSound.quest_itemget"));

                assertThat(items.collect(player, null, TROPHY_ID, 1, 5)).isTrue();
                assertThat(items.count(player, TROPHY_ID)).isEqualTo(5);
                verify(port).emit(new SoundPlayed("ItemSound.quest_middle"));

                assertThat(items.collect(player, null, TROPHY_ID, 1, 5)).isTrue();
                assertThat(items.count(player, TROPHY_ID)).isEqualTo(5);
            });
        }

        @Test
        void collectUntil_shouldSoundLikeTheEnd_onlyWithTheLastKind() {
            knows(new EtcItem(new StatSet(
                    Map.of("item_id", GOODS_ID, "name", "Goods", "is_stackable", true, "is_questitem", true))));

            WorldLoopExtension.runInPass(() -> {
                final Predicate<Player> both =
                        hunter -> items.count(hunter, TROPHY_ID) == 3 && items.count(hunter, GOODS_ID) == 3;

                assertThat(items.collectUntil(player, null, TROPHY_ID, 1, 3, 1, both))
                        .isFalse();
                verify(port).emit(new SoundPlayed("ItemSound.quest_itemget"));
                verify(port, never()).emit(new SoundPlayed("ItemSound.quest_middle"));

                assertThat(items.collectUntil(player, null, GOODS_ID, 1, 3, 1, both))
                        .isTrue();
                verify(port).emit(new SoundPlayed("ItemSound.quest_middle"));

                assertThat(items.collectUntil(player, null, GOODS_ID, 1, 3, 1, both))
                        .isTrue();
                verify(port).emit(new SoundPlayed("ItemSound.quest_middle"));
            });
        }

        /** 2,000 kills with one trophy each. */
        @ParameterizedTest(name = "with the rate {0} from {1} to {2} trophies")
        @CsvSource({"0, 0, 0", "0.5, 900, 1100", "1, 2000, 2000", "1.5, 2900, 3100", "2, 4000, 4000"})
        void collect_shouldMakeAChanceOfAFraction(float itemRate, long least, long most) {
            rateSettings.to("quest.item-drop=" + itemRate);

            WorldLoopExtension.runInPass(() -> {
                for (int kill = 0; kill < 2_000; kill++) {
                    items.collect(player, null, TROPHY_ID, 1, 0);
                }

                assertThat(items.count(player, TROPHY_ID)).isBetween(least, most);
            });
        }

        @ParameterizedTest(name = "with the rate {0}: {1} rolls")
        @CsvSource({"1, 1", "2, 1", "1.5, 2"})
        void collect_shouldRollForTheChanceOnly_whenTheRateLeavesNoFraction(float itemRate, int rolls) {
            rateSettings.to("quest.item-drop=" + itemRate);
            final RandomGenerator random = mock(RandomGenerator.class);

            try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
                clock.when(ClockBridge::random).thenReturn(random);
                WorldLoopExtension.runInPass(() -> items.collect(player, null, TROPHY_ID, 1, 0));
            }

            verify(random, times(rolls)).nextDouble();
        }

        @Test
        void collect_shouldStopAtTheLimit_alsoWithOneMoreByLuck() {
            rateSettings.to("quest.item-drop=1.5");

            WorldLoopExtension.runInPass(() -> {
                for (int kill = 0; kill < 50; kill++) {
                    items.collect(player, null, TROPHY_ID, 1, 10);
                }

                assertThat(items.count(player, TROPHY_ID)).isEqualTo(10);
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

        @ParameterizedTest
        @ValueSource(floats = {0, 0.5F, 3})
        void collect_shouldGiveAsWritten_whatIsNoQuestItem(float itemRate) {
            rateSettings.to("quest.item-drop=" + itemRate);

            WorldLoopExtension.runInPass(() -> {
                items.collect(player, null, HERB_ID, 2, 0);
                assertThat(items.count(player, HERB_ID)).isEqualTo(2);

                items.collect(player, HERB_ID, 2);
                assertThat(items.count(player, HERB_ID)).isEqualTo(4);
            });
        }

        @Test
        void collect_shouldGiveNothing_whenTheChanceIsNone() {
            WorldLoopExtension.runInPass(() -> {
                assertThat(items.collect(player, null, TROPHY_ID, 1, 1, 0, -1, true))
                        .isFalse();
                assertThat(items.count(player, TROPHY_ID)).isZero();
            });
        }

        @Test
        void collect_shouldGiveAboveTheLimitsOfTheBag_andSayThatItIsFull() {
            when(player.getInventoryLimit()).thenReturn(0);
            when(player.getQuestInventoryLimit()).thenReturn(0);
            when(player.getMaxLoad()).thenReturn(0);

            WorldLoopExtension.runInPass(() -> {
                assertThat(items.collect(player, null, TROPHY_ID, 1, 3)).isTrue();
                assertThat(items.count(player, TROPHY_ID)).isEqualTo(3);
            });
            verify(port).emit(MessageShown.of(MessageKey.YOUR_INVENTORY_IS_FULL));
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

    @Nested
    class TakeAll {
        @Test
        void takeAll_shouldTakeEveryItemOfTheKinds_alsoTheWornOne_andMindNoneOfThem() {
            final List<Integer> left = WorldLoopExtension.callInPass(() -> {
                worn(held());
                held();
                items.give(player, HERB_ID, 5);
                items.give(player, TROPHY_ID, 5);
                items.takeAll(player, RING_ID, TROPHY_ID, UNKNOWN_ID);
                return kinds();
            });

            assertThat(left).containsExactly(HERB_ID);
        }
    }

    @Nested
    class Owns {
        private final PlayerWarehouse warehouse = mock(PlayerWarehouse.class);
        private final Summon servitor = mock(Summon.class);
        private final PetInventory carried = mock(PetInventory.class);

        @BeforeEach
        void setUp() {
            when(player.getWarehouse()).thenReturn(warehouse);
            when(player.hasSummon()).thenReturn(true);
            when(player.getSummon()).thenReturn(servitor);
            when(servitor.getInventory()).thenReturn(carried);
        }

        @Test
        void owns_shouldLookIntoTheBag_theWarehouse_andTheBagOfTheServitor() {
            WorldLoopExtension.runInPass(() -> {
                assertThat(items.owns(player, RING_ID)).isFalse();

                when(carried.getItemByItemId(RING_ID)).thenReturn(mock(Item.class));
                assertThat(items.owns(player, RING_ID)).isTrue();
                when(player.hasSummon()).thenReturn(false);
                assertThat(items.owns(player, RING_ID)).isFalse();

                when(warehouse.getItemByItemId(RING_ID)).thenReturn(mock(Item.class));
                assertThat(items.owns(player, RING_ID)).isTrue();
                when(warehouse.getItemByItemId(RING_ID)).thenReturn(null);
                held();
                assertThat(items.owns(player, RING_ID)).isTrue();
            });
        }
    }

    @Nested
    class Exchange {
        @BeforeEach
        void makeRoom() {
            when(player.getInventoryLimit()).thenReturn(2);
            when(player.getMaxLoad()).thenReturn(1_000);
        }

        @Test
        void exchange_shouldTakeTheCostAndGiveTheGoods() {
            WorldLoopExtension.runInPass(() -> {
                items.give(player, HERB_ID, 5);

                assertThat(items.exchange(player, Items.item(HERB_ID, 3), Items.item(RING_ID, 1)))
                        .isEqualTo(Exchanged.DONE);

                assertThat(items.count(player, HERB_ID)).isEqualTo(2);
                assertThat(items.count(player, RING_ID)).isEqualTo(1);
            });
        }

        @Test
        void exchange_shouldMoveNothingAndLeaveTheWordToTheScript_whenTheCostIsShort() {
            WorldLoopExtension.runInPass(() -> {
                items.give(player, HERB_ID, 2);
                clearInvocations(port);

                assertThat(items.exchange(player, Items.item(HERB_ID, 3), Items.item(RING_ID, 1)))
                        .isEqualTo(Exchanged.NOT_ENOUGH);

                assertThat(items.count(player, HERB_ID)).isEqualTo(2);
                assertThat(items.has(player, RING_ID)).isFalse();
            });
            verifyNoInteractions(port);
        }

        @Test
        void exchange_shouldMoveNothingAndSayWhy_whenTheGoodsDoNotFit() {
            WorldLoopExtension.runInPass(() -> {
                items.give(player, HERB_ID, 5);
                held();
                clearInvocations(port);

                assertThat(items.exchange(player, Items.item(HERB_ID, 3), Items.item(RING_ID, 1)))
                        .isEqualTo(Exchanged.REFUSED);

                assertThat(items.count(player, HERB_ID)).isEqualTo(5);
                assertThat(items.count(player, RING_ID)).isEqualTo(1);
            });
            verify(port).emit(MessageShown.of(MessageKey.YOUR_INVENTORY_IS_FULL));
            verifyNoMoreInteractions(port);
        }

        /** The herbs lie in a stack already and would fit into the full bag, the ring would not. */
        @ParameterizedTest(name = "the item {0} is drawn")
        @ValueSource(ints = {HERB_ID, RING_ID})
        void exchangeForOneOf_shouldBeRefusedAlike_whateverWouldBeDrawn(int drawn) {
            final Supplier<OptionalInt> draw = mock();
            when(draw.get()).thenReturn(OptionalInt.of(drawn));
            WorldLoopExtension.runInPass(() -> {
                items.give(player, HERB_ID, 5);
                held();
                clearInvocations(port);

                assertThat(items.exchangeForOneOf(
                                player, List.of(Items.item(HERB_ID, 1)), List.of(HERB_ID, RING_ID), draw))
                        .isEqualTo(new Draw(Exchanged.REFUSED, OptionalInt.empty()));

                assertThat(items.count(player, HERB_ID)).isEqualTo(5);
            });
            verifyNoInteractions(draw);
            verify(port).emit(MessageShown.of(MessageKey.YOUR_INVENTORY_IS_FULL));
            verifyNoMoreInteractions(port);
        }

        @Test
        void exchangeForOneOf_shouldTakeThePrice_whenNothingIsDrawn() {
            WorldLoopExtension.runInPass(() -> {
                items.give(player, HERB_ID, 5);

                assertThat(items.exchangeForOneOf(
                                player, List.of(Items.item(HERB_ID, 3)), List.of(RING_ID), OptionalInt::empty))
                        .isEqualTo(new Draw(Exchanged.DONE, OptionalInt.empty()));

                assertThat(items.count(player, HERB_ID)).isEqualTo(2);
                assertThat(items.has(player, RING_ID)).isFalse();
            });
        }
    }

    @Nested
    class Use {
        private final IItemHandler handler = mock(IItemHandler.class);
        private final ItemHandler handlers = mock(ItemHandler.class);

        @Test
        void use_shouldUseTheFirstOfSeveral_asWithCtrlHeld() {
            when(handlers.getHandler(ring)).thenReturn(handler);

            final Item first = WorldLoopExtension.callInPass(() -> {
                final Item item = held();
                held();
                return item;
            });
            use();

            verify(handler).onItemUse(player, first, true);
            verifyNoMoreInteractions(handler);
        }

        @Test
        void use_shouldDoNothing_withoutAnItem() {
            when(handlers.getHandler(ring)).thenReturn(handler);

            use();

            verifyNoInteractions(handler);
        }

        @Test
        void use_shouldDoNothing_whenNothingIsDoneWithTheItem() {
            WorldLoopExtension.runInPass(ItemsTest.this::held);

            use();

            verify(handlers).getHandler(ring);
            verifyNoInteractions(port);
        }

        private void use() {
            try (MockedStatic<ItemHandler> known = mockStatic(ItemHandler.class)) {
                known.when(ItemHandler::getInstance).thenReturn(handlers);
                WorldLoopExtension.runInPass(() -> items.use(player, RING_ID));
            }
        }
    }

    /** A quest may name an item the datapack has lost. */
    @Test
    void items_shouldGiveNothing_whenThereIsNoSuchItem() {
        WorldLoopExtension.runInPass(() -> {
            assertThat(items.give(player, UNKNOWN_ID, 1)).isNull();
            assertThat(items.collect(player, UNKNOWN_ID, 1)).isNull();
            assertThat(items.collect(player, null, UNKNOWN_ID, 1, 0)).isFalse();
            items.reward(player, UNKNOWN_ID, 1);
        });

        verifyNoInteractions(port);
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void take_shouldRefuseACountThatIsNone(long count) {
        WorldLoopExtension.runInPass(() -> {
            held();
            assertThatIllegalArgumentException().isThrownBy(() -> items.take(player, RING_ID, count));
            assertThat(items.count(player, RING_ID)).isEqualTo(1);
        });
    }

    private static void knows(ItemTemplate template) {
        when(ItemData.getInstance().getTemplate(template.getId())).thenReturn(template);
    }

    private List<Integer> kinds() {
        return inventory.getItems().stream().map(Item::getId).toList();
    }

    private Item held() {
        final Item item = new Item(registry.allocateTransient(), ring);
        inventory.addItem(ItemProcessType.NONE, item, null, null);
        return item;
    }

    private static Item worn(Item item) {
        item.setItemLocation(ItemLocation.PAPERDOLL, Inventory.PAPERDOLL_RFINGER);
        return item;
    }
}
