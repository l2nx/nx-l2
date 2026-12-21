/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.persistence.value.item.HolderType;
import app.l2nx.engine.core.persistence.value.item.IncomingTargets;
import app.l2nx.engine.mail.ItemCount;
import app.l2nx.engine.mail.Reservation;
import app.l2nx.engine.mail.ReserveResult;
import app.l2nx.engine.mail.view.AttachmentSnapshot;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.EnchantItemOptionsData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.ItemContainer;
import app.l2nx.highfive.entity.itemcontainer.PlayerFreight;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerWarehouse;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.item.ItemReservations;
import app.l2nx.highfive.item.repository.CommittedItem;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.partition.JdbcOnLoopProbe;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.item.ItemAugmentationRepository;
import app.l2nx.highfive.repository.item.ItemElementalRepository;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.ItemVariableRepository;
import app.l2nx.highfive.repository.item.model.ItemRow;
import app.l2nx.highfive.repository.pet.PetRepository;
import app.l2nx.highfive.util.StatSet;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Mail flows on real item containers reach PostgreSQL through the production JDBC-on-loop proxy and leave
 * {@code l2nx.engine.jdbc.on.loop} at zero.
 */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("PlayerConfig")
class WorldMailLoopSideJdbcTest extends RepositoryTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final int SWORD_ID = 20_000_060;
    private static final int ARROW_ID = 20_000_061;

    private final JdbcOnLoopProbe probe = new JdbcOnLoopProbe(new SimpleMeterRegistry());
    private final WorldMailItems mailItems = new WorldMailItems(registry, new ItemReservations(registry));
    private final UUID characterId = insertCharacter();
    private final int handle = registry.handleOf(characterId);
    private final Player player = mock(Player.class);
    private final PlayerInventory inventory = new PlayerInventory(player);
    private final PlayerWarehouse warehouse = new PlayerWarehouse(player);
    private final Map<Integer, ItemTemplate> templates = Map.of(
            SWORD_ID,
            template(SWORD_ID, Map.of()),
            ARROW_ID,
            template(ARROW_ID, Map.of("is_stackable", true)),
            Inventory.ADENA_ID,
            template(Inventory.ADENA_ID, Map.of("is_stackable", true)));
    private MockedStatic<World> world;
    private MockedStatic<ItemData> itemData;
    private MockedStatic<EnchantItemOptionsData> enchantOptions;
    private long maxAdena;

    @BeforeEach
    void setUp() {
        new IdManager(registry);
        final DataSource dataSource = probe.wrap(DATA_SOURCE);
        final JdbcClient jdbc = JdbcClient.create(dataSource);
        final JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        new ItemManager(
                new ItemRepository(
                        jdbc, registry, SpringDataJdbc.over(dataSource).template(), new PetRepository(jdbc, registry)),
                new ItemAugmentationRepository(jdbc, registry),
                new ItemElementalRepository(jdbc, jdbcTemplate, registry),
                new ItemVariableRepository(jdbc, registry),
                registry,
                mock(WorldMail.class),
                mock(BackgroundQueries.class));

        when(player.getObjectId()).thenReturn(handle);
        when(player.getItemHolding()).thenReturn(new ItemHolding(() -> characterId));
        when(player.getInventory()).thenReturn(inventory);
        when(player.getWarehouse()).thenReturn(warehouse);
        final PlayerFreight freight = new PlayerFreight(player);
        when(player.getFreight()).thenReturn(freight);
        when(player.getInventoryLimit()).thenReturn(10);
        when(player.getMaxLoad()).thenReturn(100);
        when(player.checkItemManipulation(anyInt(), anyLong(), anyString()))
                .thenAnswer(call -> inventory.getItemByObjectId(call.getArgument(0)));
        world = mockStatic(World.class);
        world.when(() -> World.getPlayer(handle)).thenReturn(player);
        final ItemData data = mock(ItemData.class);
        when(data.getTemplate(anyInt())).thenAnswer(call -> templates.get(call.<Integer>getArgument(0)));
        itemData = mockStatic(ItemData.class);
        itemData.when(ItemData::getInstance).thenReturn(data);
        enchantOptions = mockStatic(EnchantItemOptionsData.class);
        enchantOptions.when(EnchantItemOptionsData::getInstance).thenReturn(mock(EnchantItemOptionsData.class));
        maxAdena = PlayerConfig.MAX_ADENA;
        PlayerConfig.MAX_ADENA = 1_000_000;
    }

    @AfterEach
    void tearDown() {
        world.close();
        itemData.close();
        enchantOptions.close();
        PlayerConfig.MAX_ADENA = maxAdena;
    }

    static Stream<Named<Consumer<WorldMailLoopSideJdbcTest>>> flows() {
        return Stream.of(
                Named.of("send with attachments and cash on delivery", WorldMailLoopSideJdbcTest::send),
                Named.of("send refused after the reservation", WorldMailLoopSideJdbcTest::sendRefused),
                Named.of("send after memory lost more of a stack than its row", WorldMailLoopSideJdbcTest::sendLost),
                Named.of("send of a whole row whose stack took in more", WorldMailLoopSideJdbcTest::sendWholeRow),
                Named.of("receive paying cash on delivery", WorldMailLoopSideJdbcTest::receive),
                Named.of(
                        "receive after memory lost more of a stack than its row",
                        WorldMailLoopSideJdbcTest::receiveLost),
                Named.of("cancel or return refused after the reservation", WorldMailLoopSideJdbcTest::receiveRefused),
                Named.of("expiry into the warehouse", WorldMailLoopSideJdbcTest::expire));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("flows")
    void flow_shouldRunNoJdbcOnTheLoop(Consumer<WorldMailLoopSideJdbcTest> flow) {
        WorldLoopExtension.runInPass(() -> flow.accept(this));

        assertThat(probe.callsOnLoop()).isZero();
    }

    @Test
    void probe_shouldCountTheLegacyDeleteOfAnItemOnTheLoop() {
        // Held by no character, the item is deleted at once on the loop.
        when(player.getItemHolding()).thenReturn(null);
        WorldLoopExtension.runInPass(
                () -> inventory.destroyItem(ItemProcessType.NONE, stored(SWORD_ID, 1), null, null));

        assertThat(probe.callsOnLoop()).isPositive();
    }

    private void send() {
        final Item sword = stored(SWORD_ID, 1);
        final Item arrows = stored(ARROW_ID, 10);
        final Item adena = stored(Inventory.ADENA_ID, 1_000);
        mailItems.applyOutgoing(
                reserved(
                        List.of(
                                new ItemCount(sword.getObjectId(), 1),
                                new ItemCount(arrows.getObjectId(), 4),
                                new ItemCount(adena.getObjectId(), 300)),
                        100),
                List.of(
                        committed(arrows, ARROW_ID, 6, ItemLocation.INVENTORY),
                        committed(adena, Inventory.ADENA_ID, 600, ItemLocation.INVENTORY)));
    }

    private void sendRefused() {
        final Item arrows = stored(ARROW_ID, 10);
        stored(Inventory.ADENA_ID, 1_000);
        mailItems.release(reserved(List.of(new ItemCount(arrows.getObjectId(), 4)), 100));
    }

    private void sendLost() {
        final Item arrows = stored(ARROW_ID, 10);
        final Item adena = stored(Inventory.ADENA_ID, 1_000);
        final Reservation reservation = reserved(List.of(new ItemCount(arrows.getObjectId(), 4)), 100);
        arrows.setCount(3);
        mailItems.applyOutgoing(
                reservation,
                List.of(
                        committed(arrows, ARROW_ID, 6, ItemLocation.INVENTORY),
                        committed(adena, Inventory.ADENA_ID, 900, ItemLocation.INVENTORY)));
    }

    private void sendWholeRow() {
        final Item arrows = stored(ARROW_ID, 10);
        final Item adena = stored(Inventory.ADENA_ID, 1_000);
        final Reservation reservation = reserved(List.of(new ItemCount(arrows.getObjectId(), 10)), 100);
        inventory.addItem(ItemProcessType.NONE, ARROW_ID, 5, null, null);
        mailItems.applyOutgoing(
                reservation, List.of(committed(adena, Inventory.ADENA_ID, 900, ItemLocation.INVENTORY)));
    }

    private void receive() {
        final Item arrows = stored(ARROW_ID, 10);
        final Item adena = stored(Inventory.ADENA_ID, 300);
        final IncomingTargets targets = targets(HolderType.INVENTORY, List.of(snapshot(ARROW_ID, 5)), -300);
        mailItems.applyIncoming(
                targets,
                List.of(
                        committed(adena, Inventory.ADENA_ID, 0, ItemLocation.INVENTORY),
                        committed(arrows, ARROW_ID, 15, ItemLocation.INVENTORY),
                        CommittedItem.builder()
                                .itemId(insertItem(characterId, SWORD_ID, 1))
                                .ownerId(characterId)
                                .location(ItemLocation.INVENTORY)
                                .locationSlot(0)
                                .itemTemplateId(SWORD_ID)
                                .count(1)
                                .elementals(List.of())
                                .arrived(1L)
                                .build()));
    }

    private void receiveLost() {
        final Item adena = stored(Inventory.ADENA_ID, 1_000);
        final IncomingTargets targets = targets(HolderType.INVENTORY, List.of(), -300);
        adena.setCount(200);
        mailItems.applyIncoming(targets, List.of(committed(adena, Inventory.ADENA_ID, 700, ItemLocation.INVENTORY)));
    }

    private void receiveRefused() {
        stored(ARROW_ID, 10);
        mailItems.release(targets(HolderType.INVENTORY, List.of(snapshot(ARROW_ID, 5)), 0));
    }

    private void expire() {
        final Item stack = stored(warehouse, ARROW_ID, 7, ItemLocation.WAREHOUSE);
        final IncomingTargets targets = targets(HolderType.WAREHOUSE, List.of(snapshot(ARROW_ID, 4)), 0);
        mailItems.applyIncoming(targets, List.of(committed(stack, ARROW_ID, 11, ItemLocation.WAREHOUSE)));
    }

    private Reservation reserved(List<ItemCount> items, long fee) {
        return ((ReserveResult.Reserved<Reservation>) mailItems.reserve(handle, items, fee)).value();
    }

    private IncomingTargets targets(HolderType holder, List<AttachmentSnapshot> items, long adena) {
        return ((ReserveResult.Reserved<IncomingTargets>) mailItems.incomingTargets(handle, holder, items, adena))
                .value();
    }

    private Item stored(int itemTemplateId, long count) {
        return stored(inventory, itemTemplateId, count, ItemLocation.INVENTORY);
    }

    private Item stored(ItemContainer container, int itemTemplateId, long count, ItemLocation location) {
        final UUID itemId = insertItem(characterId, itemTemplateId, count);
        final Item item = Item.restoreFromDb(
                handle,
                ItemRow.builder()
                        .objectId(registry.handleOf(itemId))
                        .itemId(itemTemplateId)
                        .count(count)
                        .location(location)
                        .mana(-1)
                        .version(1)
                        .build());
        container.addCommitted(item);
        return item;
    }

    private CommittedItem committed(Item item, int itemTemplateId, long count, ItemLocation location) {
        return CommittedItem.builder()
                .itemId(registry.idOf(item.getObjectId()))
                .ownerId(characterId)
                .location(location)
                .itemTemplateId(itemTemplateId)
                .count(count)
                .elementals(List.of())
                .build();
    }

    private static AttachmentSnapshot snapshot(int itemTemplateId, long count) {
        return AttachmentSnapshot.builder()
                .itemTemplateId(itemTemplateId)
                .count(count)
                .enchantOptions(List.of())
                .build();
    }

    private static EtcItem template(int itemTemplateId, Map<String, Object> stats) {
        final Map<String, Object> all = new HashMap<>(stats);
        all.put("item_id", itemTemplateId);
        all.put("name", "Item " + itemTemplateId);
        return new EtcItem(new StatSet(all));
    }
}
