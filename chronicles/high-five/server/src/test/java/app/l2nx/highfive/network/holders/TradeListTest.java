/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.holders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemInfo;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.network.protocol.p267.serverpackets.InventoryUpdate;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.util.StatSet;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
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
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class TradeListTest {
    private static final int OWNER = 268_435_600;
    private static final int PLAYER = 268_435_601;
    private static final int SWORD_ID = 20_000_060;
    private static final int ARROW_ID = 20_000_061;
    private static final int ANVIL_ID = 20_000_062;
    private static final long PRICE = 500;
    private static final int REMOVED = 3;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final EtcItem sword = new EtcItem(new StatSet(Map.of("item_id", SWORD_ID, "name", "Sword")));
    private final EtcItem anvil = new EtcItem(new StatSet(Map.of("item_id", ANVIL_ID, "name", "Anvil", "weight", 10)));
    private final EtcItem arrows =
            new EtcItem(new StatSet(Map.of("item_id", ARROW_ID, "name", "Arrow", "is_stackable", true)));
    private final EtcItem adena =
            new EtcItem(new StatSet(Map.of("item_id", Inventory.ADENA_ID, "name", "Adena", "is_stackable", true)));
    private final Player owner = mock(Player.class);
    private final Player player = mock(Player.class);
    private final PlayerInventory ownerInventory = new PlayerInventory(owner);
    private final PlayerInventory playerInventory = new PlayerInventory(player);
    private final List<Item> registered = new ArrayList<>();
    private MockedStatic<ItemData> itemData;
    private long maxAdena;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        new IdManager(registry);
        new ItemManager(mock(ItemRepository.class), registry, mock(WorldMail.class), mock(BackgroundQueries.class));

        final Field field = Player.class.getDeclaredField("inventory");
        field.setAccessible(true);
        field.set(owner, ownerInventory);
        field.set(player, playerInventory);
        for (Player trader : List.of(owner, player)) {
            when(trader.isOnline()).thenReturn(true);
            when(trader.isPlayer()).thenReturn(true);
            when(trader.controller()).thenReturn(trader);
            when(trader.checkItemManipulation(anyInt(), anyLong(), anyString())).thenCallRealMethod();
            when(trader.getInventoryLimit()).thenReturn(80);
            when(trader.getName()).thenReturn("Trader");
        }
        when(owner.getObjectId()).thenReturn(OWNER);
        when(owner.getInventory()).thenReturn(ownerInventory);
        when(player.getObjectId()).thenReturn(PLAYER);
        when(player.getInventory()).thenReturn(playerInventory);

        final ItemData data = mock(ItemData.class);
        when(data.getTemplate(SWORD_ID)).thenReturn(sword);
        when(data.getTemplate(ARROW_ID)).thenReturn(arrows);
        when(data.getTemplate(ANVIL_ID)).thenReturn(anvil);
        itemData = mockStatic(ItemData.class);
        itemData.when(ItemData::getInstance).thenReturn(data);

        maxAdena = PlayerConfig.MAX_ADENA;
        PlayerConfig.MAX_ADENA = 1_000_000;
    }

    @AfterEach
    void tearDown() {
        WorldLoopExtension.runInPass(() -> registered.forEach(World::removeObject));
        itemData.close();
        PlayerConfig.MAX_ADENA = maxAdena;
    }

    @Nested
    class PrivateStoreBuy {
        @Test
        void privateStoreBuy_shouldShowTheBuyerTheAdenaRemoved_whenThePriceSpendsAllOfIt() {
            final int[] coins = new int[1];
            final int result = WorldLoopExtension.callInPass(() -> {
                World.addObject(owner);
                final Item offered = held(ownerInventory, sword, 1);
                held(ownerInventory, adena, 1);
                coins[0] = held(playerInventory, adena, PRICE).getObjectId();
                final TradeList list = new TradeList(owner);
                list.addItem(offered.getObjectId(), 1, PRICE);
                try {
                    return list.privateStoreBuy(
                            player, Set.of(new RequestTrade(offered.getObjectId(), SWORD_ID, 1, PRICE)));
                } finally {
                    World.removeObject(owner);
                }
            });

            assertThat(result).isZero();
            assertThat(lastUpdateOf(player, coins[0]))
                    .extracting(ItemInfo::getChange)
                    .isEqualTo(REMOVED);
        }

        /** The packet of a purchase names an object and a price, no kind of item. */
        @ParameterizedTest(name = "slots {0}, load {1}: refused {2}")
        @CsvSource({"3, 100, 0", "2, 100, 1", "3, 9, 1"})
        void privateStoreBuy_shouldAskForRoomAndLoad_whenOnlyTheObjectIsNamed(int slots, int load, int refused) {
            when(player.getInventoryLimit()).thenReturn(slots);
            when(player.getMaxLoad()).thenReturn(load);
            final int result = WorldLoopExtension.callInPass(() -> {
                World.addObject(owner);
                final Item offered = held(ownerInventory, anvil, 1);
                held(playerInventory, adena, 2 * PRICE);
                held(playerInventory, sword, 1);
                final TradeList list = new TradeList(owner);
                list.addItem(offered.getObjectId(), 1, PRICE);
                try {
                    return list.privateStoreBuy(player, Set.of(new RequestTrade(offered.getObjectId(), 1, PRICE)));
                } finally {
                    World.removeObject(owner);
                }
            });

            assertThat(result).isEqualTo(refused);
        }

        @Test
        void privateStoreBuy_shouldMoveNothing_whenTheOwnerCannotHoldThePrice() {
            final long[] actual = WorldLoopExtension.callInPass(() -> {
                World.addObject(owner);
                final Item offered = held(ownerInventory, sword, 1);
                held(ownerInventory, adena, PlayerConfig.MAX_ADENA - PRICE + 1);
                held(playerInventory, adena, 2 * PRICE);
                final TradeList list = new TradeList(owner);
                list.addItem(offered.getObjectId(), 1, PRICE);
                try {
                    list.privateStoreBuy(player, Set.of(new RequestTrade(offered.getObjectId(), 1, PRICE)));
                    return new long[] {playerInventory.getAdena(), ownerInventory.getInventoryItemCount(SWORD_ID, -1)};
                } finally {
                    World.removeObject(owner);
                }
            });

            assertThat(actual).containsExactly(2 * PRICE, 1);
        }

        // The packet collects the requests in a set: a stack asked for twice is bought once, at its price once.
        @Test
        void privateStoreBuy_shouldChargeOnce_whenTheSameStackIsRequestedTwice() {
            final long[] actual = WorldLoopExtension.callInPass(() -> {
                World.addObject(owner);
                final Item offered = held(ownerInventory, arrows, 10);
                final Item coins = held(playerInventory, adena, 20 * PRICE);
                final TradeList list = new TradeList(owner);
                list.addItem(offered.getObjectId(), 10, PRICE);
                final Set<RequestTrade> requests = new HashSet<>();
                requests.add(new RequestTrade(offered.getObjectId(), ARROW_ID, 10, PRICE));
                requests.add(new RequestTrade(offered.getObjectId(), ARROW_ID, 10, PRICE));
                try {
                    list.privateStoreBuy(player, requests);
                    return new long[] {coins.getCount(), playerInventory.getInventoryItemCount(ARROW_ID, -1)};
                } finally {
                    World.removeObject(owner);
                }
            });

            assertThat(actual).containsExactly(10 * PRICE, 10);
        }

        @Test
        void privateStoreBuy_shouldSellNothing_whenOnlyAPartOfAPackagedStackIsRequested() {
            final long[] actual = WorldLoopExtension.callInPass(() -> {
                World.addObject(owner);
                final Item offered = held(ownerInventory, arrows, 10);
                final Item coins = held(playerInventory, adena, 20 * PRICE);
                final TradeList list = new TradeList(owner);
                list.setPackaged(true);
                list.addItem(offered.getObjectId(), 10, PRICE);
                try {
                    list.privateStoreBuy(player, Set.of(new RequestTrade(offered.getObjectId(), ARROW_ID, 1, PRICE)));
                    return new long[] {coins.getCount(), playerInventory.getInventoryItemCount(ARROW_ID, -1)};
                } finally {
                    World.removeObject(owner);
                }
            });

            assertThat(actual).containsExactly(20 * PRICE, 0);
        }

        @Test
        void privateStoreBuy_shouldSellNothing_whenAnEntryOfThePackageIsLeftOut() {
            final long[] actual = WorldLoopExtension.callInPass(() -> {
                World.addObject(owner);
                final Item offered = held(ownerInventory, arrows, 10);
                final Item coins = held(playerInventory, adena, 20 * PRICE);
                final TradeList list = new TradeList(owner);
                list.setPackaged(true);
                list.addItem(offered.getObjectId(), 10, PRICE);
                list.addItem(held(ownerInventory, sword, 1).getObjectId(), 1, PRICE);
                try {
                    list.privateStoreBuy(player, Set.of(new RequestTrade(offered.getObjectId(), ARROW_ID, 10, PRICE)));
                    return new long[] {coins.getCount(), playerInventory.getInventoryItemCount(ARROW_ID, -1)};
                } finally {
                    World.removeObject(owner);
                }
            });

            assertThat(actual).containsExactly(20 * PRICE, 0);
        }

        @Test
        void privateStoreBuy_shouldLinkNoSave_whenThePaymentFails() throws ReflectiveOperationException {
            final PlayerInventory refusing = spy(new PlayerInventory(player));
            final Field field = Player.class.getDeclaredField("inventory");
            field.setAccessible(true);
            field.set(player, refusing);
            when(player.getInventory()).thenReturn(refusing);
            doReturn(null)
                    .when(refusing)
                    .destroyItemByItemId(eq(ItemProcessType.BUY), eq(Inventory.ADENA_ID), anyLong(), any(), any());
            final UUID playerId = EntityIds.next();
            final UUID ownerId = EntityIds.next();
            when(player.getItemHolding()).thenReturn(new ItemHolding(() -> playerId, _ -> {}));
            when(owner.getItemHolding()).thenReturn(new ItemHolding(() -> ownerId, _ -> {}));

            final boolean linked = WorldLoopExtension.callInPass(() -> {
                World.addObject(owner);
                final Item offered = held(ownerInventory, sword, 1);
                held(refusing, adena, PRICE);
                final TradeList list = new TradeList(owner);
                list.addItem(offered.getObjectId(), 1, PRICE);
                try {
                    list.privateStoreBuy(player, Set.of(new RequestTrade(offered.getObjectId(), SWORD_ID, 1, PRICE)));
                    return WorldPartition.writeBehind().isLinked(playerId)
                            || WorldPartition.writeBehind().isLinked(ownerId);
                } finally {
                    World.removeObject(owner);
                }
            });

            assertThat(linked).isFalse();
        }
    }

    @Nested
    class Confirm {
        @Test
        void confirm_shouldMoveNothing_whenThePartnerConfirmedATradeWithSomebodyElse() {
            final long[] actual = WorldLoopExtension.callInPass(() -> {
                World.addObject(owner);
                World.addObject(player);
                final Item offered = held(ownerInventory, sword, 1);
                final TradeList list = tradeOf(owner, player);
                list.addItem(offered.getObjectId(), 1);
                final Player accomplice = mock(Player.class);
                tradeOf(accomplice, player);
                tradeOf(player, accomplice).confirm();
                try {
                    final boolean confirmed = list.confirm();
                    return new long[] {
                        confirmed ? 1 : 0,
                        ownerInventory.getInventoryItemCount(SWORD_ID, -1),
                        playerInventory.getInventoryItemCount(SWORD_ID, -1)
                    };
                } finally {
                    World.removeObject(owner);
                    World.removeObject(player);
                }
            });

            assertThat(actual).containsExactly(0, 1, 0);
        }

        @Test
        void confirm_shouldMoveNothing_whenThePartnerCannotHoldTheAdena() {
            when(owner.getMaxLoad()).thenReturn(1_000);
            when(player.getMaxLoad()).thenReturn(1_000);
            final long[] actual = WorldLoopExtension.callInPass(() -> {
                World.addObject(owner);
                World.addObject(player);
                final Item offered = held(ownerInventory, sword, 1);
                final Item price = held(ownerInventory, adena, PRICE);
                held(playerInventory, adena, PlayerConfig.MAX_ADENA - PRICE + 1);
                final TradeList list = tradeOf(owner, player);
                list.addItem(offered.getObjectId(), 1);
                list.addItem(price.getObjectId(), PRICE);
                tradeOf(player, owner).confirm();
                try {
                    list.confirm();
                    return new long[] {ownerInventory.getInventoryItemCount(SWORD_ID, -1), ownerInventory.getAdena()};
                } finally {
                    World.removeObject(owner);
                    World.removeObject(player);
                }
            });

            assertThat(actual).containsExactly(1, PRICE);
        }

        @Test
        void confirm_shouldExchangeTheItems_whenBothConfirmTheSameTrade() {
            when(owner.getMaxLoad()).thenReturn(1_000);
            when(player.getMaxLoad()).thenReturn(1_000);
            final long[] actual = WorldLoopExtension.callInPass(() -> {
                World.addObject(owner);
                World.addObject(player);
                final Item offered = held(ownerInventory, sword, 1);
                final TradeList list = tradeOf(owner, player);
                list.addItem(offered.getObjectId(), 1);
                tradeOf(player, owner).confirm();
                try {
                    list.confirm();
                    return new long[] {
                        ownerInventory.getInventoryItemCount(SWORD_ID, -1),
                        playerInventory.getInventoryItemCount(SWORD_ID, -1)
                    };
                } finally {
                    World.removeObject(owner);
                    World.removeObject(player);
                }
            });

            assertThat(actual).containsExactly(0, 1);
        }

        @Test
        void confirm_shouldEndTheTradeAndMoveNothing_whenAnItemIsNoLongerWhatThePartnerSaw() {
            final long[] actual = WorldLoopExtension.callInPass(() -> {
                World.addObject(owner);
                World.addObject(player);
                final Item offered = held(ownerInventory, sword, 1);
                offered.setEnchantLevel(16);
                final TradeList list = tradeOf(owner, player);
                list.addItem(offered.getObjectId(), 1);
                tradeOf(player, owner).confirm();
                offered.setEnchantLevel(0);
                try {
                    list.confirm();
                    return new long[] {
                        ownerInventory.getInventoryItemCount(SWORD_ID, -1),
                        playerInventory.getInventoryItemCount(SWORD_ID, -1)
                    };
                } finally {
                    World.removeObject(owner);
                    World.removeObject(player);
                }
            });

            assertThat(actual).containsExactly(1, 0);
            verify(owner).cancelActiveTrade();
        }

        private TradeList tradeOf(Player trader, Player partner) {
            final TradeList list = new TradeList(trader);
            list.setPartner(partner);
            when(trader.getActiveTradeList()).thenReturn(list);
            return list;
        }
    }

    @Nested
    class PrivateStoreSell {
        @Test
        void privateStoreSell_shouldShowTheStoreOwnerTheAdenaRemoved_whenThePriceSpendsAllOfIt() {
            final int[] coins = new int[1];
            final boolean sold = WorldLoopExtension.callInPass(() -> {
                final Item wanted = registered(new Item(registry.allocateTransient(), sword));
                coins[0] = held(ownerInventory, adena, PRICE).getObjectId();
                final Item offered = held(playerInventory, sword, 1);
                held(playerInventory, adena, 1);
                final TradeList list = new TradeList(owner);
                list.addItem(wanted.getObjectId(), 1, PRICE);
                return list.privateStoreSell(
                        player, new RequestTrade[] {new RequestTrade(offered.getObjectId(), SWORD_ID, 1, PRICE)});
            });

            assertThat(sold).isTrue();
            assertThat(lastUpdateOf(owner, coins[0]))
                    .extracting(ItemInfo::getChange)
                    .isEqualTo(REMOVED);
        }
    }

    @Nested
    class RoomOfTheStoreOwner {
        @ParameterizedTest(name = "slots {0}, load {1}: sold {2}")
        @CsvSource({"2, 100, true", "1, 100, false", "2, 9, false"})
        void privateStoreSell_shouldBuyOnly_whatTheOwnerCanCarry(int slots, int load, boolean expected) {
            when(owner.getInventoryLimit()).thenReturn(slots);
            when(owner.getMaxLoad()).thenReturn(load);
            final boolean sold = WorldLoopExtension.callInPass(() -> {
                final Item wanted = registered(new Item(registry.allocateTransient(), anvil));
                held(ownerInventory, adena, 2 * PRICE);
                final Item offered = held(playerInventory, anvil, 1);
                held(playerInventory, adena, 1);
                final TradeList list = new TradeList(owner);
                list.addItem(wanted.getObjectId(), 1, PRICE);
                return list.privateStoreSell(
                        player, new RequestTrade[] {new RequestTrade(offered.getObjectId(), ANVIL_ID, 1, PRICE)});
            });

            assertThat(sold).isEqualTo(expected);
        }
    }

    private Item held(PlayerInventory inventory, EtcItem template, long count) {
        final Item item = registered(new Item(registry.allocateTransient(), template));
        item.setCount(count);
        inventory.addItem(ItemProcessType.NONE, item, null, null);
        return item;
    }

    private Item registered(Item item) {
        World.addObject(item);
        registered.add(item);
        return item;
    }

    private static ItemInfo lastUpdateOf(Player trader, int objectId) {
        final ArgumentCaptor<InventoryUpdate> updates = ArgumentCaptor.forClass(InventoryUpdate.class);
        verify(trader, atLeastOnce()).sendInventoryUpdate(updates.capture());
        return updates.getValue().getItemEntries().get(objectId);
    }
}
