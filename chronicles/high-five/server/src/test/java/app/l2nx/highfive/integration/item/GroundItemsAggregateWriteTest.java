/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.item;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.OptionData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.GroundItemsAggregate;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemsOnGroundManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.GroundItemRepository;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.pet.PetRepository;
import app.l2nx.highfive.util.StatSet;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

/** The items lying on the ground: what memory holds after a change is what the database holds after a save. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GeneralConfig")
@ResourceLock("ground_items")
class GroundItemsAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final UUID GROUND_ITEMS_ID = AggregateIds.named(GroundItemsAggregate.TYPE);
    private static final int TEMPLATE_ID = 57;

    private final GroundItemRepository groundRows = DATA.repository(GroundItemRepository.class);
    private final ItemsOnGroundManager manager = new ItemsOnGroundManager(
            groundRows,
            new ItemRepository(JDBC, registry, DATA.template(), new PetRepository(JDBC, registry)),
            DATA.template());
    private final EtcItem template =
            new EtcItem(new StatSet(Map.of("item_id", TEMPLATE_ID, "name", "Adena", "is_stackable", true)));
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    private boolean saveDroppedItems;
    private Set<Integer> protectedItems;
    private UUID storedId;

    @BeforeEach
    void storeGroundItems() {
        saveDroppedItems = GeneralConfig.SAVE_DROPPED_ITEM;
        protectedItems = GeneralConfig.LIST_PROTECTED_ITEMS;
        GeneralConfig.SAVE_DROPPED_ITEM = true;
        GeneralConfig.LIST_PROTECTED_ITEMS = Set.of();
        new IdManager(registry);
        final ItemData items = mock(ItemData.class);
        when(items.getTemplate(anyInt())).thenReturn(template);
        bind(ItemData.class, ItemData::getInstance, items);
        bind(OptionData.class, OptionData::getInstance, mock(OptionData.class));
        bind(CursedWeaponsManager.class, CursedWeaponsManager::getInstance, mock(CursedWeaponsManager.class));
        WorldLoopExtension.runInPass(World::init);
        installWriteBehind();

        JDBC.sql("DELETE FROM ground_items").update();
        storedId = insertGroundItem();
        WorldLoopExtension.runInPass(manager::load);
    }

    @AfterEach
    void restore() {
        // The world outlives the test: its items would take the handles other tests allocate.
        WorldLoopExtension.runInPass(() -> World.getVisibleObjects().stream()
                .filter(Item.class::isInstance)
                .filter(object -> ((Item) object).getId() == TEMPLATE_ID)
                .toList()
                .forEach(World::removeObject));
        bridges.forEach(MockedStatic::close);
        GeneralConfig.SAVE_DROPPED_ITEM = saveDroppedItems;
        GeneralConfig.LIST_PROTECTED_ITEMS = protectedItems;
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private Item stored() {
        return (Item) World.findObject(registry.handleOf(storedId));
    }

    private static UUID insertGroundItem() {
        final UUID id = EntityIds.next();
        JDBC.sql("""
            INSERT INTO ground_items (id, item_template_id, count, enchant_level, x, y, z, dropped_at, protected)
            VALUES (?, ?, 100, 0, 10, 20, -30, NULL, true)\
            """).params(id, TEMPLATE_ID).update();
        return id;
    }

    private static void insertItemRow(UUID id, UUID ownerId, ItemLocation location) {
        JDBC.sql("""
            INSERT INTO items (
                id, owner_id, item_template_id, count, enchant_level, location, location_slot,
                custom_type1, custom_type2, version)
            VALUES (?, ?, ?, 100, 0, ?, ?, 0, 0, 7)\
            """)
                .param(id)
                .param(ownerId)
                .param(TEMPLATE_ID)
                .param(location.name())
                .param(ownerId == null ? null : 0)
                .update();
    }

    private static void installWriteBehind() {
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));
    }

    private void restart() {
        installWriteBehind();
        WorldLoopExtension.runInPass(manager::load);
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(GROUND_ITEMS_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    @Nested
    class Load {
        @Test
        void load_shouldGoOnWithTheRowOfTheItem_whenItWasSavedOnTheGround() {
            final UUID dropped = insertGroundItem();
            insertItemRow(dropped, null, ItemLocation.VOID);
            JDBC.sql("INSERT INTO item_augmentations (item_id, augmentation_id) VALUES (?, 12345)")
                    .param(dropped)
                    .update();
            JDBC.sql("INSERT INTO item_elementals (item_id, element, element_value) VALUES (?, 0, 150)")
                    .param(dropped)
                    .update();

            restart();

            WorldLoopExtension.runInPass(() -> {
                final Item actual = (Item) World.findObject(registry.handleOf(dropped));
                assertThat(actual.getVersion()).isEqualTo(7);
                assertThat(actual.getCount()).isEqualTo(100);
                assertThat(actual.isSpawned()).isTrue();
                assertThat(actual.isAugmented()).isTrue();
                assertThat(actual.getElementals()).hasSize(1);
            });
        }

        @Test
        void load_shouldKeepTheRowOfASavedItem_whenSavingIsOff() {
            final UUID dropped = insertGroundItem();
            insertItemRow(dropped, null, ItemLocation.VOID);
            GeneralConfig.SAVE_DROPPED_ITEM = false;

            restart();

            WorldLoopExtension.runInPass(() ->
                    assertThat(World.findObject(registry.handleOf(dropped))).isNull());
            assertThat(JDBC.sql("SELECT version FROM items WHERE id = ?")
                            .param(dropped)
                            .query(Long.class)
                            .single())
                    .isEqualTo(7);
        }

        @Test
        void load_shouldForgetAnItemHeldElsewhere_whenSavingIsOff() {
            final UUID pickedUp = insertGroundItem();
            insertItemRow(pickedUp, insertCharacter(), ItemLocation.INVENTORY);
            GeneralConfig.SAVE_DROPPED_ITEM = false;

            restart();

            assertThat(groundRows.existsById(pickedUp)).isFalse();
        }

        @Test
        void load_shouldTakeTheCountAndTheEnchantLevelOfTheItem_whenACrashKeptOlderOnesOnTheGround() {
            final UUID dropped = insertGroundItem();
            insertItemRow(dropped, null, ItemLocation.VOID);
            JDBC.sql("UPDATE items SET count = 40, enchant_level = 7 WHERE id = ?")
                    .param(dropped)
                    .update();

            restart();

            WorldLoopExtension.runInPass(() -> {
                final Item actual = (Item) World.findObject(registry.handleOf(dropped));
                assertThat(actual.getCount()).isEqualTo(40);
                assertThat(actual.getEnchantLevel()).isEqualTo(7);
            });
        }

        @Test
        void load_shouldTakeTheCountAndTheEnchantLevelOfTheGround_whenNoCharacterEverHeldTheItem() {
            final UUID dropped = insertGroundItem();
            JDBC.sql("UPDATE ground_items SET count = 40, enchant_level = 3 WHERE id = ?")
                    .param(dropped)
                    .update();

            restart();

            WorldLoopExtension.runInPass(() -> {
                final Item actual = (Item) World.findObject(registry.handleOf(dropped));
                assertThat(actual.getCount()).isEqualTo(40);
                assertThat(actual.getEnchantLevel()).isEqualTo(3);
            });
        }

        @Test
        void load_shouldLeaveTheItemWithItsOwner_whenACrashKeptItOnTheGroundToo() {
            final UUID pickedUp = insertGroundItem();
            insertItemRow(pickedUp, insertCharacter(), ItemLocation.INVENTORY);

            restart();

            WorldLoopExtension.runInPass(() ->
                    assertThat(World.findObject(registry.handleOf(pickedUp))).isNull());
            save();
            assertThat(groundRows.existsById(pickedUp)).isFalse();
        }
    }

    @Nested
    class Save {
        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void save_shouldWriteTheGroundItemsAsMemoryHoldsThem(Consumer<GroundItemsAggregateWriteTest> change) {
            WorldLoopExtension.runInPass(() -> change.accept(GroundItemsAggregateWriteTest.this));

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(groundRows.findAll())
                    .containsExactlyInAnyOrderElementsOf(WorldLoopExtension.callInPass(manager::groundRows));
        }

        static Stream<Named<Consumer<GroundItemsAggregateWriteTest>>> changes() {
            return Stream.of(
                    Named.of("insert: an item dropped", t -> {
                        final Item dropped = new Item(t.registry.handleOf(EntityIds.next()), t.template);
                        dropped.setCount(5);
                        dropped.setXYZ(1, 2, 3);
                        t.manager.save(dropped);
                    }),
                    Named.of("update: an item moved", t -> t.stored().setXYZ(11, 21, -31)),
                    Named.of("delete: an item picked up", t -> t.manager.removeObject(t.stored())));
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(GROUND_ITEMS_ID));

            assertThat(actual).isFalse();
        }
    }
}
