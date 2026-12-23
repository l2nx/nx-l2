/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.character.repository.ItemsPart;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.entity.itemcontainer.ClanWarehouse;
import app.l2nx.highfive.entity.itemcontainer.ItemContainer;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerRefund;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.util.StatSet;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.MockedStatic;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

/** Items that go to a merchant and come back, through the real containers and saves, against a table in memory. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class HeldAgainTest {
    private static final int SWORD_ID = 20_000_071;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final EtcItem sword = new EtcItem(new StatSet(Map.of("item_id", SWORD_ID, "name", "Sword")));
    private final Player first = mock(Player.class);
    private final Player second = mock(Player.class);
    private final PlayerInventory bag = new PlayerInventory(first);
    private final PlayerInventory otherBag = new PlayerInventory(second);
    private final Map<UUID, ItemEntity> table = new HashMap<>();
    private final Map<UUID, ItemEntity> transaction = new HashMap<>();
    private final List<Runnable> executor = new ArrayList<>();
    private MockedStatic<ItemData> itemData;
    private boolean databaseIsDown;
    private int failedSaves;
    private PlayerRefund merchant;
    private ClanWarehouse warehouse;
    private Item item;

    /** What the item is when the first sale comes. */
    enum Row {
        /** Has an id, as one that was used or whose first save failed, and no row yet. */
        NONE,
        STORED,
        /** The save that writes its first row runs. */
        BEING_WRITTEN
    }

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        final ItemRepository items = mock(ItemRepository.class);
        when(items.save(any())).thenAnswer(call -> write(call.getArgument(0)));
        when(items.findVersion(any()))
                .thenAnswer(call -> Optional.ofNullable(transaction.get(call.<UUID>getArgument(0)))
                        .map(ItemEntity::version));
        doAnswer(call -> {
                    remove(call.getArgument(0));
                    return null;
                })
                .when(items)
                .delete(any(ItemEntity.class));
        new IdManager(registry);
        new ItemManager(items, registry, mock(WorldMail.class), mock(BackgroundQueries.class));

        final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
        when(transactions.getTransaction(any())).thenAnswer(_ -> {
            if (databaseIsDown) {
                throw new CannotCreateTransactionException("No connection");
            }
            transaction.clear();
            transaction.putAll(table);
            return mock(TransactionStatus.class);
        });
        doAnswer(_ -> {
                    table.clear();
                    table.putAll(transaction);
                    return null;
                })
                .when(transactions)
                .commit(any());
        doAnswer(_ -> {
                    failedSaves++;
                    return null;
                })
                .when(transactions)
                .rollback(any());
        WorldLoopExtension.installWriteBehind(
                new AggregateWriter(mock(JdbcTemplate.class), transactions, executor::add, new SimpleMeterRegistry()));

        final Field field = Player.class.getDeclaredField("inventory");
        field.setAccessible(true);
        field.set(first, bag);
        field.set(second, otherBag);
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(registry.handleOf(EntityIds.next()));
        final ItemData data = mock(ItemData.class);
        when(data.getTemplate(SWORD_ID)).thenReturn(sword);
        itemData = mockStatic(ItemData.class);
        itemData.when(ItemData::getInstance).thenReturn(data);
        WorldLoopExtension.runInPass(() -> {
            player(first, bag);
            player(second, otherBag);
            merchant = new PlayerRefund(first);
            warehouse = new ClanWarehouse(clan);
            item = new Item(registry.allocateTransient(), sword);
            item.setCount(1);
            LiveItems.add(item);
            bag.addItem(ItemProcessType.NONE, item, null, null);
            item.getPersistentId();
        });
    }

    @AfterEach
    void tearDown() {
        itemData.close();
        WorldLoopExtension.runInPass(LiveItems::forgetAll);
    }

    private void player(Player player, PlayerInventory inventory) {
        final UUID characterId = EntityIds.next();
        final ItemHolding holding = new ItemHolding(() -> characterId, _ -> {});
        when(player.getObjectId()).thenReturn(registry.handleOf(characterId));
        when(player.getItemHolding()).thenReturn(holding);
        when(player.getInventory()).thenReturn(inventory);
        when(player.isPlayer()).thenReturn(true);
        when(player.controller()).thenReturn(player);
        when(player.getInventoryLimit()).thenReturn(80);
        when(player.getMaxLoad()).thenReturn(Integer.MAX_VALUE);
        when(player.getPort()).thenReturn(ClientPort.DETACHED);
        WorldPartition.writeBehind()
                .register(new Character(
                        characterId,
                        List.of(new ItemsPart(characterId, () -> heldBy(inventory), holding, registry)
                                .part(List.of(), new Table(), held -> stored(characterId, held)))));
    }

    private static List<Item> heldBy(ItemContainer container) {
        final List<Item> items = new ArrayList<>();
        container.collectItemsIncludingPending(items, _ -> true);
        return items;
    }

    private Map<UUID, ItemEntity> stored(UUID ownerId, Collection<UUID> held) {
        final Map<UUID, ItemEntity> rows = new HashMap<>(transaction);
        rows.values().removeIf(row -> !ownerId.equals(row.ownerId()) && !held.contains(row.id()));
        return rows;
    }

    private void move(ItemContainer from, ItemContainer to) {
        WorldLoopExtension.runInPass(
                () -> assertThat(from.transferItem(ItemProcessType.TRANSFER, item.getObjectId(), 1, to, first, null))
                        .isNotNull());
    }

    private void save(Player player) {
        WorldLoopExtension.runInPass(() ->
                WorldPartition.writeBehind().save(player.getItemHolding().characterId(), CommitMode.PERIODIC, _ -> {}));
    }

    private void write() {
        WorldLoopExtension.drain(executor);
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    private void settle() {
        for (int pass = 0; pass < 10; pass++) {
            write();
            WorldLoopExtension.passAfter(Duration.ofSeconds(10));
            save(first);
            save(second);
        }
        write();
        // It would be tried again and might hide what was wrong.
        assertThat(failedSaves).as("saves the table has refused").isZero();
    }

    private void failTheSave() {
        save(first);
        databaseIsDown = true;
        write();
        databaseIsDown = false;
    }

    private void before(Row row) {
        switch (row) {
            case NONE -> {}
            case STORED -> settle();
            case BEING_WRITTEN -> save(first);
        }
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Row.class)
    void save_shouldKeepNoRow_ofAnItemSoldForGood(Row row) {
        before(row);
        move(bag, merchant);
        move(merchant, bag);
        move(bag, warehouse);
        move(warehouse, bag);
        move(bag, merchant);

        settle();

        assertThat(table).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Row.class)
    void save_shouldKeepTheRowOfTheNextHolder(Row row) {
        before(row);
        move(bag, merchant);
        move(merchant, bag);
        move(bag, otherBag);

        settle();

        assertThat(table.values()).extracting(ItemEntity::ownerId).containsExactly(otherId());
    }

    @Test
    void save_shouldKeepTheRowOfTheNextHolder_whenTheSaleIsBeingWritten() {
        before(Row.STORED);
        move(bag, merchant);
        save(first);
        move(merchant, bag);
        move(bag, otherBag);

        settle();

        assertThat(table.values()).extracting(ItemEntity::ownerId).containsExactly(otherId());
    }

    @Test
    void save_shouldKeepTheRow_whenTheItemIsBackAfterTheSaveOfItsSaleHasFailed() {
        before(Row.STORED);
        move(bag, merchant);
        failTheSave();
        move(merchant, bag);

        settle();

        assertThat(table.values()).extracting(ItemEntity::location).containsExactly(ItemLocation.INVENTORY);
    }

    @Test
    void save_shouldKeepNoRow_whenTheItemIsSoldAgainAfterTheSaveOfItsSaleHasFailed() {
        before(Row.STORED);
        move(bag, merchant);
        failTheSave();
        move(merchant, bag);
        move(bag, merchant);

        settle();

        assertThat(table).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Row.class)
    void save_shouldKeepNoRow_ofAnItemDestroyedAfterItCameBack(Row row) {
        before(row);
        move(bag, merchant);
        move(merchant, bag);
        move(bag, warehouse);
        move(warehouse, bag);
        WorldLoopExtension.runInPass(() -> bag.destroyItem(ItemProcessType.DESTROY, item, first, null));

        settle();

        assertThat(table).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Row.class)
    void save_shouldKeepTheRowOfTheWarehouse(Row row) {
        before(row);
        move(bag, merchant);
        move(merchant, bag);
        move(bag, otherBag);
        move(otherBag, warehouse);

        settle();

        assertThat(table.values()).extracting(ItemEntity::location).containsExactly(ItemLocation.CLANWH);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(
            value = Row.class,
            names = {"STORED", "BEING_WRITTEN"})
    void save_shouldKeepNoRow_ofAnItemSoldTwice(Row row) {
        before(row);
        move(bag, merchant);
        move(merchant, bag);
        move(bag, merchant);

        settle();

        assertThat(table).isEmpty();
    }

    private UUID otherId() {
        return WorldLoopExtension.callInPass(() -> second.getItemHolding().characterId());
    }

    private ItemEntity write(ItemEntity row) {
        assertStored(row);
        final ItemEntity written = row.toBuilder().version(row.version() + 1).build();
        transaction.put(row.id(), written);
        return written;
    }

    private void remove(ItemEntity row) {
        assertStored(row);
        transaction.remove(row.id());
    }

    private void assertStored(ItemEntity row) {
        final ItemEntity stored = transaction.get(row.id());
        if ((stored == null ? 0 : stored.version()) != row.version()) {
            throw new OptimisticLockingFailureException(row + " over " + stored);
        }
    }

    private record Character(UUID id, List<AggregatePart<?, ?>> parts) implements Aggregate {
        @Override
        public String type() {
            return "character";
        }
    }

    private final class Table implements PartWriter<ItemEntity> {
        @Override
        public List<ItemEntity> insert(List<ItemEntity> rows) {
            return rows.stream().map(HeldAgainTest.this::write).toList();
        }

        @Override
        public List<ItemEntity> update(List<ItemEntity> rows) {
            return insert(rows);
        }

        @Override
        public void delete(Collection<ItemEntity> rows) {
            rows.forEach(HeldAgainTest.this::remove);
        }
    }
}
