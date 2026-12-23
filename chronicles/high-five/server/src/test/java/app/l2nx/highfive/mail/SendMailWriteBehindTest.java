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

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.HolderReader;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.persistence.value.item.Holder;
import app.l2nx.engine.core.persistence.value.item.HolderType;
import app.l2nx.engine.core.persistence.value.item.IncomingTargets;
import app.l2nx.engine.core.persistence.value.item.ItemMovement;
import app.l2nx.engine.core.persistence.value.item.ItemTransfer;
import app.l2nx.engine.mail.ItemCount;
import app.l2nx.engine.mail.Reservation;
import app.l2nx.engine.mail.ReserveResult;
import app.l2nx.engine.mail.view.AttachmentSnapshot;
import app.l2nx.highfive.character.CharacterAggregate;
import app.l2nx.highfive.character.repository.ItemRows;
import app.l2nx.highfive.character.repository.ItemsPart;
import app.l2nx.highfive.data.xml.EnchantItemOptionsData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.item.ItemReservations;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.item.PlayerWarehouse;
import app.l2nx.highfive.item.repository.ItemRowRepository;
import app.l2nx.highfive.mail.repository.MailItemRepository;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.model.CharacterItemReuse;
import app.l2nx.highfive.repository.character.model.CharacterShortcut;
import app.l2nx.highfive.repository.item.ItemAugmentationRepository;
import app.l2nx.highfive.repository.item.ItemElementalRepository;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.pet.PetRepository;
import app.l2nx.highfive.repository.pet.model.PetEntity;
import app.l2nx.highfive.util.StatSet;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * A mail's committed item rows against the write-behind of a loaded character: the next save neither writes them
 * again nor touches a row the mail took.
 */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SendMailWriteBehindTest extends RepositoryTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final int SWORD_ID = 20_000_060;
    private static final int ARROW_ID = 20_000_061;
    private static final int COLLAR_ID = 20_000_062;

    private final SpringDataJdbc data = SpringDataJdbc.over(DATA_SOURCE);
    private final ItemRepository itemRows = new ItemRepository(
            JDBC,
            new NamedParameterJdbcTemplate(JDBC_TEMPLATE),
            registry,
            data.template(),
            new PetRepository(JDBC, registry));
    private final MailItemRepository mailRows = new MailItemRepository(
            JDBC,
            new ManualGameClock(NOW, ZoneOffset.UTC),
            itemRows,
            new ItemRowRepository(
                    JDBC,
                    itemRows,
                    new ItemAugmentationRepository(JDBC, registry),
                    new ItemElementalRepository(JDBC, JDBC_TEMPLATE, registry),
                    new PetRepository(JDBC, registry)));
    private final WorldMailItems mailItems = new WorldMailItems(registry, new ItemReservations(registry));
    private final UUID characterId = insertCharacter();
    private final int handle = registry.handleOf(characterId);
    private final Player player = mock(Player.class);
    private final PlayerInventory inventory = new PlayerInventory(player);
    private final PlayerWarehouse warehouse = new PlayerWarehouse(player);
    private final ItemHolding holding = new ItemHolding(() -> characterId, _ -> {});
    private final Map<Integer, ItemTemplate> templates = Map.of(
            SWORD_ID, template(SWORD_ID, Map.of()),
            ARROW_ID, template(ARROW_ID, Map.of("is_stackable", true)),
            COLLAR_ID, template(COLLAR_ID, Map.of()));
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private MockedStatic<World> world;
    private MockedStatic<ItemData> itemData;
    private MockedStatic<EnchantItemOptionsData> enchantOptions;
    private AggregatePart<UUID, ItemEntity> items;

    @BeforeEach
    void setUp() {
        new IdManager(registry);
        new ItemManager(itemRows, registry, mock(WorldMail.class), mock(BackgroundQueries.class));
        when(player.getObjectId()).thenReturn(handle);
        when(player.getCharacterId()).thenReturn(characterId);
        when(player.getInventory()).thenReturn(inventory);
        when(player.getWarehouse()).thenReturn(warehouse);
        when(player.getItemHolding()).thenReturn(holding);
        when(player.getInventoryLimit()).thenReturn(10);
        when(player.getMaxLoad()).thenReturn(100);
        when(player.checkItemManipulation(anyInt(), anyLong(), anyString()))
                .thenAnswer(call -> inventory.getItemByObjectId(call.getArgument(0)));
        when(player.containerItems()).thenAnswer(call -> {
            final List<Item> held = new ArrayList<>();
            inventory.collectItemsIncludingPending(held, _ -> true);
            warehouse.collectItemsIncludingPending(held, _ -> true);
            return held;
        });
        world = mockStatic(World.class);
        world.when(() -> World.getPlayer(handle)).thenReturn(player);
        final ItemData itemTemplates = mock(ItemData.class);
        when(itemTemplates.getTemplate(anyInt())).thenAnswer(call -> templates.get(call.<Integer>getArgument(0)));
        itemData = mockStatic(ItemData.class);
        itemData.when(ItemData::getInstance).thenReturn(itemTemplates);
        enchantOptions = mockStatic(EnchantItemOptionsData.class);
        enchantOptions.when(EnchantItemOptionsData::getInstance).thenReturn(mock(EnchantItemOptionsData.class));
    }

    @AfterEach
    void tearDown() {
        world.close();
        itemData.close();
        enchantOptions.close();
    }

    @Nested
    class Send {
        @Test
        void applyOutgoing_shouldLeaveNothingToSave_whenAStackStaysAndARowLeftWhole() {
            final UUID swordId = insertItem(characterId, SWORD_ID, 1);
            final UUID arrowsId = insertItem(characterId, ARROW_ID, 10);
            load();
            final UUID mailId = insertMail();
            final Reservation reservation = WorldLoopExtension.callInPass(() -> reserved(List.of(
                    new ItemCount(registry.handleOf(swordId), 1), new ItemCount(registry.handleOf(arrowsId), 4))));
            final List<ItemMovement> movements = mailRows.toMail(mailId, reservation.items());

            WorldLoopExtension.runInPass(
                    () -> mailItems.applyOutgoing(reservation, mailRows.rows(reservation.changedItems(movements))));

            assertThat(WorldLoopExtension.callInPass(() -> items.changes().isEmpty()))
                    .as("the next diff")
                    .isTrue();
            save();
            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            final ItemEntity sword = data.template().findById(swordId, ItemEntity.class);
            assertThat(sword.mailId()).isEqualTo(mailId);
            assertThat(sword.ownerId()).isNull();
            assertThat(data.template().findById(arrowsId, ItemEntity.class).count())
                    .isEqualTo(6);
        }
    }

    @Nested
    class Receive {
        @Test
        void applyIncoming_shouldPutTheArrivedItemInTheSavedRows() throws Exception {
            load();
            final UUID mailId = insertMail();
            final UUID swordId =
                    itemRows.save(mailItem(mailId, SWORD_ID).build()).id();

            receive(mailId, SWORD_ID);

            assertThat(WorldLoopExtension.callInPass(() -> items.changes().isEmpty()))
                    .as("the next diff")
                    .isTrue();
            assertThat(WorldLoopExtension.callInPass(
                            () -> inventory.getItemByObjectId(registry.handleOf(swordId)) != null))
                    .isTrue();
        }

        @Test
        void applyIncoming_shouldKeepThePetOfAControlItem() throws Exception {
            load();
            final UUID mailId = insertMail();
            final PetEntity pet = PetEntity.builder()
                    .name("Rex")
                    .level(55)
                    .currentHp(900)
                    .currentMp(300)
                    .exp(1000)
                    .sp(20)
                    .fed(80)
                    .build();
            final UUID collarId =
                    itemRows.save(mailItem(mailId, COLLAR_ID).pet(pet).build()).id();

            receive(mailId, COLLAR_ID);
            save();

            assertThat(WorldLoopExtension.callInPass(() -> inventory
                            .getItemByObjectId(registry.handleOf(collarId))
                            .getPet()))
                    .isEqualTo(pet);
            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(data.template().findById(collarId, ItemEntity.class).pet())
                    .isEqualTo(pet);
        }

        private void receive(UUID mailId, int itemTemplateId) throws Exception {
            final IncomingTargets targets = WorldLoopExtension.callInPass(
                    () -> ((ReserveResult.Reserved<IncomingTargets>) mailItems.incomingTargets(
                                    handle, HolderType.INVENTORY, List.of(snapshot(itemTemplateId)), 0))
                            .value());
            final ItemTransfer transfer = mailRows.toCharacter(mailId, Holder.inventory(characterId), List.of());
            WorldLoopExtension.runInPass(() -> mailItems.applyIncoming(targets, transfer.rows()));
        }

        private static ItemEntity.ItemEntityBuilder mailItem(UUID mailId, int itemTemplateId) {
            return ItemEntity.builder()
                    .id(EntityIds.next())
                    .mailId(mailId)
                    .itemTemplateId(itemTemplateId)
                    .count(1)
                    .location(ItemLocation.MAIL);
        }
    }

    private void load() {
        final List<ItemEntity> stored =
                itemRows.findOwned(characterId, Set.of(ItemLocation.INVENTORY, ItemLocation.PAPERDOLL));
        WorldLoopExtension.runInPass(() -> {
            for (ItemEntity row : stored) {
                final Item item = Item.restoreStored(handle, row);
                item.setHolder(holding);
                inventory.addCommitted(item);
            }
            items = new ItemsPart(characterId, player::containerItems, holding, registry)
                    .part(stored, itemRows, new HolderReader<>(characterId, new ItemRows(itemRows)));
            WorldPartition.writeBehind()
                    .register(CharacterAggregate.builder()
                            .id(characterId)
                            .player(player)
                            .parts(List.of(
                                    items,
                                    empty(CharacterAggregate.SHORTCUTS, CharacterShortcut::id),
                                    empty(CharacterAggregate.ITEM_REUSES, CharacterItemReuse::id)))
                            .build());
        });
    }

    /** What points to an item is told when its row leaves. */
    private static <K, R> AggregatePart<K, R> empty(String table, Function<R, K> key) {
        return AggregatePart.keyed(table, List.of(), List::of, key, new TemplatePartWriter<>(null), List::of);
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(characterId, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    private Reservation reserved(List<ItemCount> attached) {
        return ((ReserveResult.Reserved<Reservation>) mailItems.reserve(handle, attached, 0)).value();
    }

    private static UUID insertMail() {
        final UUID id = EntityIds.next();
        JDBC.sql("""
            INSERT INTO mails (id, type, receiver_name, subject, attachments, sent_at, expires_at)
            VALUES (?, 'SYSTEM', 'receiver', 'subject', 'ATTACHED', ?, ?)\
            """)
                .param(id)
                .param(NOW.atOffset(ZoneOffset.UTC))
                .param(NOW.plus(Duration.ofDays(15)).atOffset(ZoneOffset.UTC))
                .update();
        return id;
    }

    private static AttachmentSnapshot snapshot(int itemTemplateId) {
        return AttachmentSnapshot.builder()
                .itemTemplateId(itemTemplateId)
                .count(1)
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
