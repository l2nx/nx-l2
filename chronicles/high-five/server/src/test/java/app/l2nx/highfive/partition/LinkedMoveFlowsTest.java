/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.data.xml.EnchantItemOptionsData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.auction.ItemAuctionState;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.item.ClanWarehouse;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.itemauction.AuctionItem;
import app.l2nx.highfive.itemauction.ItemAuction;
import app.l2nx.highfive.itemauction.ItemAuctionManager;
import app.l2nx.highfive.itemauction.repository.ItemAuctionRepository;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.trade.StoreDeals;
import app.l2nx.highfive.trade.StoreRow;
import app.l2nx.highfive.util.StatSet;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.MockedStatic;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ITEM")
class LinkedMoveFlowsTest {
    private static final int SELLER = 268_435_700;
    private static final int BUYER = 268_435_701;
    private static final int SWORD_ID = 20_000_070;
    private static final long PRICE = 500;
    private static final String FIRST = "first";
    private static final String SECOND = "second";
    private static final String CLAN_WAREHOUSE = "clan warehouse";
    private static final String BID = "bid";

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final EtcItem sword = new EtcItem(new StatSet(Map.of("item_id", SWORD_ID, "name", "Sword")));
    private final EtcItem adena =
            new EtcItem(new StatSet(Map.of("item_id", Inventory.ADENA_ID, "name", "Adena", "is_stackable", true)));
    private final Player seller = mock(Player.class);
    private final Player buyer = mock(Player.class);
    private final PlayerInventory sellerInventory = new PlayerInventory(seller);
    private final PlayerInventory buyerInventory = new PlayerInventory(buyer);
    private final ItemRepository items = mock(ItemRepository.class);
    private final ItemAuctionRepository auctions = mock(ItemAuctionRepository.class);
    private final List<String> actual = new ArrayList<>();
    private final List<Item> registered = new ArrayList<>();
    private final int clanHandle = registry.handleOf(EntityIds.next());
    private final Set<String> writtenInTransaction = new HashSet<>();
    private boolean failed;
    private MockedStatic<ItemData> itemData;
    private final ChangedSetting<ItemSettings> maxAdena = ChangedSetting.of(GameSettings.ITEM, "max-adena=1000000");

    enum Flow {
        EXCHANGE,
        PRIVATE_STORE_BUY,
        PRIVATE_STORE_SELL,
        CLAN_WAREHOUSE_DEPOSIT,
        CLAN_WAREHOUSE_WITHDRAW,
        CLAN_WAREHOUSE_PASS_ON,
        ITEM_AUCTION_BID
    }

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        new IdManager(registry);
        new ItemManager(items, registry, mock(WorldMail.class), mock(BackgroundQueries.class));
        new ItemAuctionManager(auctions, mock(BackgroundQueries.class));
        when(items.save(any())).thenAnswer(call -> {
            write(CLAN_WAREHOUSE);
            return call.getArgument(0);
        });
        doAnswer(_ -> {
                    write(BID);
                    return null;
                })
                .when(auctions)
                .saveBid(anyInt(), any());

        final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
        when(transactions.getTransaction(any())).thenAnswer(_ -> {
            writtenInTransaction.clear();
            actual.add("begin");
            return mock(TransactionStatus.class);
        });
        doAnswer(_ -> actual.add("commit")).when(transactions).commit(any());
        doAnswer(_ -> actual.add("rollback")).when(transactions).rollback(any());
        WorldLoopExtension.installWriteBehind(
                new AggregateWriter(mock(JdbcTemplate.class), transactions, Runnable::run, new SimpleMeterRegistry()));

        final Field field = Player.class.getDeclaredField("inventory");
        field.setAccessible(true);
        field.set(seller, sellerInventory);
        field.set(buyer, buyerInventory);
        for (Player trader : List.of(seller, buyer)) {
            when(trader.isOnline()).thenReturn(true);
            when(trader.isPlayer()).thenReturn(true);
            when(trader.controller()).thenReturn(trader);
            when(trader.checkItemManipulation(anyInt(), anyLong(), anyString())).thenCallRealMethod();
            when(trader.getInventoryLimit()).thenReturn(80);
            when(trader.getMaxLoad()).thenReturn(Integer.MAX_VALUE);
            when(trader.getName()).thenReturn("Trader");
        }
        when(seller.getObjectId()).thenReturn(SELLER);
        when(seller.getInventory()).thenReturn(sellerInventory);
        when(buyer.getObjectId()).thenReturn(BUYER);
        when(buyer.getInventory()).thenReturn(buyerInventory);
        when(seller.getPort()).thenReturn(ClientPort.DETACHED);
        when(buyer.getPort()).thenReturn(ClientPort.DETACHED);

        final ItemData data = mock(ItemData.class);
        when(data.getTemplate(SWORD_ID)).thenReturn(sword);
        when(data.getTemplate(Inventory.ADENA_ID)).thenReturn(adena);
        itemData = mockStatic(ItemData.class);
        itemData.when(ItemData::getInstance).thenReturn(data);
    }

    @AfterEach
    void tearDown() {
        WorldLoopExtension.runInPass(() -> registered.forEach(LiveItems::remove));
        itemData.close();
        maxAdena.close();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Flow.class)
    void flow_shouldCommitNeitherHolder_whenTheSecondFailsToWrite_andBothTogetherOnTheRetry(Flow flow) {
        final List<String> holders = WorldLoopExtension.callInPass(() -> {
            World.addObject(seller);
            World.addObject(buyer);
            return run(flow);
        });
        WorldLoopExtension.passAfter(Duration.ZERO);

        assertThat(actual).as("the failed write").hasSize(4).startsWith("begin").endsWith("rollback");
        assertThat(actual.get(2)).as("the failed write").endsWith(" failed");
        assertThat(List.of(actual.get(1), actual.get(2).replace(" failed", "")))
                .as("the failed write")
                .containsExactlyInAnyOrderElementsOf(holders);

        actual.clear();
        for (int pass = 0; (pass < 10) && actual.isEmpty(); pass++) {
            WorldLoopExtension.passAfter(Duration.ofSeconds(10));
        }
        WorldLoopExtension.runInPass(() -> {
            World.removeObject(seller);
            World.removeObject(buyer);
        });

        assertThat(actual).as("the retry").hasSize(4).startsWith("begin").endsWith("commit");
        assertThat(actual.subList(1, 3)).as("the retry").containsExactlyInAnyOrderElementsOf(holders);
    }

    private static void settleStoreDeal(Item item, Player from, Player to) {
        final StoreRow row = new StoreRow(item.getObjectId(), item.getId(), 1, PRICE);
        assertThat(StoreDeals.settle(List.of(new StoreDeals.Line(row, item, 1)), from, to, to))
                .isNull();
    }

    private static void mayExchange(Player player) {
        final AccessLevel level = mock(AccessLevel.class);
        when(level.allowTransaction()).thenReturn(true);
        when(player.getAccessLevel()).thenReturn(level);
        when(player.getEffectList()).thenReturn(mock(EffectList.class));
        when(player.getAppearance()).thenReturn(mock(PlayerAppearance.class));
        when(player.getPort()).thenReturn(ClientPort.DETACHED);
    }

    /** Runs the flow and names its two holders. */
    private List<String> run(Flow flow) {
        holding(seller);
        holding(buyer);
        return switch (flow) {
            case EXCHANGE -> {
                final Item offered = held(sellerInventory, sword, 1);
                final Item coins = held(buyerInventory, adena, PRICE);
                register(seller, FIRST);
                register(buyer, SECOND);
                for (Player player : List.of(seller, buyer)) {
                    mayExchange(player);
                }
                World.addObject(seller);
                World.addObject(buyer);
                try (MockedStatic<EnchantItemOptionsData> options = mockStatic(EnchantItemOptionsData.class)) {
                    options.when(EnchantItemOptionsData::getInstance).thenReturn(mock(EnchantItemOptionsData.class));
                    Exchanges.open(seller, buyer);
                    Exchanges.offer(seller, offered.getObjectId(), 1);
                    Exchanges.offer(buyer, coins.getObjectId(), PRICE);
                    Exchanges.confirm(buyer);
                    Exchanges.confirm(seller);
                } finally {
                    World.removeObject(seller);
                    World.removeObject(buyer);
                }
                yield List.of(FIRST, SECOND);
            }
            case PRIVATE_STORE_BUY -> {
                final Item offered = held(sellerInventory, sword, 1);
                held(buyerInventory, adena, PRICE);
                register(buyer, FIRST);
                register(seller, SECOND);
                settleStoreDeal(offered, seller, buyer);
                yield List.of(FIRST, SECOND);
            }
            case PRIVATE_STORE_SELL -> {
                final Item offered = held(buyerInventory, sword, 1);
                held(sellerInventory, adena, PRICE);
                register(buyer, FIRST);
                register(seller, SECOND);
                settleStoreDeal(offered, buyer, seller);
                yield List.of(FIRST, SECOND);
            }
            case CLAN_WAREHOUSE_DEPOSIT -> {
                final Item stack = held(sellerInventory, adena, PRICE);
                register(seller, FIRST);
                sellerInventory.transferItem(
                        ItemProcessType.TRANSFER, stack.getObjectId(), PRICE / 2, clanWarehouse(), seller, null);
                yield List.of(FIRST, CLAN_WAREHOUSE);
            }
            case CLAN_WAREHOUSE_WITHDRAW -> {
                held(sellerInventory, adena, 1);
                register(seller, FIRST);
                final ClanWarehouse warehouse = clanWarehouse();
                final Item stored = held(warehouse, adena, PRICE);
                stored.setVersion(1);
                // Stocking the warehouse outside a move writes its row at once; only the withdraw is watched.
                actual.clear();
                warehouse.transferItem(
                        ItemProcessType.TRANSFER, stored.getObjectId(), PRICE / 2, sellerInventory, seller, null);
                yield List.of(FIRST, CLAN_WAREHOUSE);
            }
            case CLAN_WAREHOUSE_PASS_ON -> {
                final Item passedOn = held(sellerInventory, sword, 1);
                register(seller, FIRST);
                register(buyer, SECOND);
                final ClanWarehouse warehouse = clanWarehouse();
                sellerInventory.transferItem(
                        ItemProcessType.TRANSFER, passedOn.getObjectId(), 1, warehouse, seller, null);
                warehouse.transferItem(
                        ItemProcessType.TRANSFER, passedOn.getObjectId(), 1, buyerInventory, buyer, null);
                yield List.of(FIRST, SECOND);
            }
            case ITEM_AUCTION_BID -> {
                held(buyerInventory, adena, PRICE);
                register(buyer, FIRST);
                final AuctionItem item = new AuctionItem(1, 1, 1, SWORD_ID, 1, new StatSet(Map.of()));
                new ItemAuction(1, 1, 0, Long.MAX_VALUE, item, new ArrayList<>(), ItemAuctionState.STARTED, null)
                        .registerBid(buyer, PRICE);
                yield List.of(FIRST, BID);
            }
        };
    }

    private ClanWarehouse clanWarehouse() {
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(clanHandle);
        return new ClanWarehouse(clan);
    }

    // The second holder written in the first attempt fails, after the first one was written in the same transaction.
    private void write(String holder) {
        if (!writtenInTransaction.add(holder)) {
            return;
        }
        if (!failed && (writtenInTransaction.size() == 2)) {
            failed = true;
            actual.add(holder + " failed");
            throw new IllegalStateException("The write of " + holder + " fails once");
        }
        actual.add(holder);
    }

    private void holding(Player player) {
        final UUID characterId = EntityIds.next();
        when(player.getItemHolding()).thenReturn(new ItemHolding(() -> characterId, _ -> {}));
    }

    // Registered once stocked, so the saved rows are the stocked state and the flow alone makes the difference.
    private void register(Player player, String name) {
        final PlayerInventory inventory = player.getInventory();
        final Map<Integer, Long> stored = counts(inventory);
        WorldPartition.writeBehind()
                .register(new Character(
                        player.getItemHolding().characterId(),
                        List.of(new AggregatePart<>(
                                "items", stored, () -> counts(inventory), new Side(name), _ -> stored))));
    }

    private Item held(ItemContainer container, EtcItem template, long count) {
        final Item item = new Item(registry.allocateTransient(), template);
        item.setCount(count);
        registered.add(item);
        LiveItems.add(item);
        container.addItem(ItemProcessType.NONE, item, null, null);
        return item;
    }

    private static Map<Integer, Long> counts(ItemContainer container) {
        final List<Item> into = new ArrayList<>();
        container.collectItemsIncludingPending(into, _ -> true);
        final Map<Integer, Long> rows = new HashMap<>();
        into.forEach(item -> rows.put(item.getObjectId(), item.getCount()));
        return Map.copyOf(rows);
    }

    private record Character(UUID id, List<AggregatePart<?, ?>> parts) implements Aggregate {
        @Override
        public String type() {
            return "character";
        }
    }

    private final class Side implements PartWriter<Long> {
        private final String name;

        Side(String name) {
            this.name = name;
        }

        @Override
        public List<Long> insert(List<Long> rows) {
            return update(rows);
        }

        @Override
        public List<Long> update(List<Long> rows) {
            write(name);
            return rows;
        }

        @Override
        public void delete(Collection<Long> rows) {
            write(name);
        }
    }
}
