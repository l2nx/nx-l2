/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import app.l2nx.engine.core.persistence.aggregate.RowChanges;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.mechanics.variables.ItemVariables;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.model.GroundItem;
import app.l2nx.highfive.repository.item.model.ItemAugmentation;
import app.l2nx.highfive.repository.item.model.ItemElemental;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.item.model.ItemVariable;
import app.l2nx.highfive.repository.pet.model.PetEntity;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.ints.IntList;
import java.lang.reflect.RecordComponent;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ItemsPartTest {
    private static final int ITEM_ID = 20_000_002;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final IdManager ids = new IdManager(registry);
    private final EtcItem template = new EtcItem(new StatSet(Map.of("item_id", ITEM_ID, "name", "x")));
    private final UUID characterId = EntityIds.next();
    private final int characterHandle = registry.handleOf(characterId);
    private final ItemHolding holding = new ItemHolding(() -> null);
    private final List<Item> owned = new ArrayList<>();
    private final ItemsPart items = new ItemsPart(characterId, () -> List.copyOf(owned), holding, registry);

    private record Diffed(UUID itemId, RowChanges<UUID, ItemEntity> changes) {}

    private static final class NoWrites implements PartWriter<ItemEntity> {
        @Override
        public List<ItemEntity> insert(List<ItemEntity> rows) {
            return rows;
        }

        @Override
        public List<ItemEntity> update(List<ItemEntity> rows) {
            return rows;
        }

        @Override
        public void delete(Collection<ItemEntity> rows) {}
    }

    private Item stored() {
        final Item item = new Item(registry.handleOf(EntityIds.next()), template);
        item.setOwnerId(characterHandle);
        item.setItemLocation(ItemLocation.INVENTORY);
        item.setVersion(1);
        item.addScript(new ItemVariables(List.of()));
        item.setHolder(holding);
        return item;
    }

    private ItemEntity row(Item item) {
        return ItemEntity.builder()
                .id(registry.idOf(item.getObjectId()))
                .ownerId(characterId)
                .itemTemplateId(ITEM_ID)
                .count(1)
                .location(ItemLocation.INVENTORY)
                .locationSlot(0)
                .version(1)
                .build();
    }

    private AggregatePart<UUID, ItemEntity> part(List<ItemEntity> loaded) {
        return items.part(loaded, new NoWrites(), held -> Map.of());
    }

    // Built from the row's record components, so a new column joins by itself.
    @Nested
    class UnchangedItem {
        private ItemEntity full(UUID itemId) {
            return ItemEntity.builder()
                    .id(itemId)
                    .ownerId(characterId)
                    .itemTemplateId(ITEM_ID)
                    .count(7)
                    .location(ItemLocation.INVENTORY)
                    .locationSlot(3)
                    .enchantLevel(4)
                    .customType1(5)
                    .customType2(6)
                    .manaLeft(8)
                    .expiresAt(Instant.parse("2027-01-01T00:00:00Z"))
                    .version(9)
                    .augmentation(new ItemAugmentation(10))
                    .elementals(Set.of(new ItemElemental((byte) 1, 11)))
                    .variables(Set.of(ItemVariable.builder()
                            .name("visualId")
                            .content("12")
                            .build()))
                    .pet(PetEntity.builder().name("Wolf").level(13).build())
                    .build();
        }

        private ItemEntity savedAgain(ItemEntity stored, ItemEntity saved) {
            return WorldLoopExtension.callInPass(() -> {
                final ItemData data = mock(ItemData.class);
                when(data.getTemplate(ITEM_ID)).thenReturn(template);
                try (MockedStatic<ItemData> itemData = mockStatic(ItemData.class)) {
                    itemData.when(ItemData::getInstance).thenReturn(data);
                    return Item.restoreStored(characterHandle, registry.handleOf(stored.id()), stored)
                            .toEntity(stored.id(), characterId, saved);
                }
            });
        }

        @Test
        void toEntity_shouldReuseTheSavedRow_whenNothingChanged() {
            final ItemEntity stored = full(EntityIds.next());

            assertThat(savedAgain(stored, stored)).isSameAs(stored);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("app.l2nx.highfive.character.repository.ItemsPartTest#itemColumns")
        void toEntity_shouldNotReuseTheSavedRow_whenTheColumnDiffers(RecordComponent column) {
            final ItemEntity stored = full(EntityIds.next());

            final ItemEntity actual = savedAgain(stored, with(stored, column));

            assertThat(actual).isEqualTo(stored);
        }

        private static ItemEntity with(ItemEntity row, RecordComponent changed) {
            final RecordComponent[] columns = ItemEntity.class.getRecordComponents();
            final Object[] values = new Object[columns.length];
            try {
                for (int i = 0; i < columns.length; i++) {
                    final Object value = columns[i].getAccessor().invoke(row);
                    values[i] =
                            columns[i].getName().equals(changed.getName()) ? other(columns[i].getType(), value) : value;
                }
                return ItemEntity.class
                        .getDeclaredConstructor(
                                Stream.of(columns).map(RecordComponent::getType).toArray(Class<?>[]::new))
                        .newInstance(values);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        private static Object other(Class<?> type, Object value) {
            if (type == UUID.class) {
                return EntityIds.next();
            } else if ((type == int.class) || (type == Integer.class)) {
                return (Integer) value + 1;
            } else if (type == long.class) {
                return (Long) value + 1;
            } else if (type == Instant.class) {
                return ((Instant) value).plusSeconds(1);
            } else if (type == ItemLocation.class) {
                return ItemLocation.PAPERDOLL;
            } else if (type == Set.class) {
                return Set.of();
            } else if ((type == ItemAugmentation.class) || (type == PetEntity.class)) {
                return null;
            } else if (type == GroundItem.class) {
                return GroundItem.builder().x(1).y(2).z(3).build();
            }
            throw new IllegalArgumentException("Teach this test another value of " + type);
        }
    }

    static Stream<Named<RecordComponent>> itemColumns() {
        return Stream.of(ItemEntity.class.getRecordComponents()).map(column -> Named.of(column.getName(), column));
    }

    @Nested
    class Changes {
        @Test
        void changes_shouldLeaveOutAPendingItem() {
            final Diffed actual = WorldLoopExtension.callInPass(() -> {
                final Item sword = stored();
                final Item arrows = stored();
                owned.addAll(List.of(sword, arrows));
                WorldPartition.pendingItems().reserve(IntList.of(arrows.getObjectId()));
                try {
                    return new Diffed(
                            registry.idOf(sword.getObjectId()), part(List.of()).changes());
                } finally {
                    WorldPartition.pendingItems().release(IntList.of(arrows.getObjectId()));
                }
            });

            assertThat(actual.changes().inserts()).containsOnlyKeys(actual.itemId());
        }

        @Test
        void changes_shouldDeleteTheRow_whenTheHeldItemWasDestroyed() {
            final Diffed actual = WorldLoopExtension.callInPass(() -> {
                final Item sword = stored();
                owned.add(sword);
                final UUID swordId = registry.idOf(sword.getObjectId());
                final AggregatePart<UUID, ItemEntity> part = part(List.of(row(sword)));
                owned.remove(sword);

                ItemManager.destroyItem(ItemProcessType.DESTROY, sword, null, null);

                return new Diffed(swordId, part.changes());
            });

            assertThat(actual.changes().deletes()).containsOnlyKeys(actual.itemId());
            assertThat(actual.changes().releases()).isEmpty();
        }

        @Test
        void changes_shouldDeleteTheRowUnderItsVersion_whenAnItemReceivedSinceTheLastSaveWasDestroyed() {
            final List<Diffed> actual = WorldLoopExtension.callInPass(() -> {
                final Item sword = stored();
                owned.add(sword);
                final UUID swordId = registry.idOf(sword.getObjectId());
                final AggregatePart<UUID, ItemEntity> giver = part(List.of(row(sword)));
                final ItemHolding receiverHolding = new ItemHolding(() -> null);
                final AggregatePart<UUID, ItemEntity> receiver = new ItemsPart(
                                EntityIds.next(), List::of, receiverHolding, registry)
                        .part(List.of(), new NoWrites(), held -> Map.of());
                owned.remove(sword);
                sword.setHolder(receiverHolding);

                ItemManager.destroyItem(ItemProcessType.DESTROY, sword, null, null);

                return List.of(new Diffed(swordId, giver.changes()), new Diffed(swordId, receiver.changes()));
            });

            assertThat(actual.getFirst().changes().deletes()).isEmpty();
            assertThat(actual.getFirst().changes().releases())
                    .containsExactly(actual.getFirst().itemId());
            assertThat(actual.getLast().changes().deletes())
                    .containsOnlyKeys(actual.getLast().itemId());
            assertThat(actual.getLast().changes().deletes().values())
                    .singleElement()
                    .extracting(ItemEntity::version)
                    .isEqualTo(1L);
        }

        @Test
        void changes_shouldReleaseTheRowWithoutAWrite_whenAnotherCharacterHoldsTheItem() {
            final Diffed actual = WorldLoopExtension.callInPass(() -> {
                final Item sword = stored();
                owned.add(sword);
                final AggregatePart<UUID, ItemEntity> part = part(List.of(row(sword)));
                owned.remove(sword);

                sword.setHolder(new ItemHolding(() -> null));

                return new Diffed(registry.idOf(sword.getObjectId()), part.changes());
            });

            assertThat(actual.changes().isEmpty()).isTrue();
            assertThat(actual.changes().releases()).containsExactly(actual.itemId());
        }

        @Test
        void changes_shouldWriteADroppedItemOwnerlessInTheVoid_whileItsDropperHoldsIt() {
            final List<RowChanges<UUID, ItemEntity>> actual = WorldLoopExtension.callInPass(() -> {
                final Item sword = stored();
                owned.add(sword);
                final AggregatePart<UUID, ItemEntity> part = part(List.of(row(sword)));
                owned.remove(sword);
                sword.setOwnerId(0);
                sword.setItemLocation(ItemLocation.VOID);
                sword.setSpawned(true);
                holding.dropped(sword);
                final RowChanges<UUID, ItemEntity> onTheGround = part.changes();

                sword.setSpawned(false);
                sword.setHolder(new ItemHolding(() -> null));

                return List.of(onTheGround, part.changes());
            });

            assertThat(actual.getFirst().updates().values()).singleElement().satisfies(row -> {
                assertThat(row.ownerId()).isNull();
                assertThat(row.location()).isEqualTo(ItemLocation.VOID);
                assertThat(row.locationSlot()).isNull();
            });
            final RowChanges<UUID, ItemEntity> pickedUp = actual.getLast();
            assertThat(pickedUp.isEmpty()).isTrue();
            assertThat(pickedUp.releases()).hasSize(1);
        }
    }

    @Nested
    class Committed {
        @Test
        void committed_shouldGiveTheLiveItemTheVersionItsRowWasWrittenWith() {
            final long actual = WorldLoopExtension.callInPass(() -> {
                final Item arrows = new Item(registry.allocateTransient(), template);
                arrows.setOwnerId(characterHandle);
                arrows.setItemLocation(ItemLocation.INVENTORY);
                owned.add(arrows);
                final ItemEntity inserted =
                        part(List.of()).changes().inserts().values().iterator().next();

                items.committed(
                        Map.of(inserted.id(), inserted.toBuilder().version(1).build()), Set.of());

                return arrows.getVersion();
            });

            assertThat(actual).isOne();
        }

        @Test
        void committed_shouldLeaveTheLiveItemWithoutARow_whenItsRowWasDeleted() {
            final long actual = WorldLoopExtension.callInPass(() -> {
                final Item sold = stored();
                World.addObject(sold);
                try {
                    items.committed(Map.of(), Set.of(registry.idOf(sold.getObjectId())));
                    return sold.getVersion();
                } finally {
                    World.removeObject(sold);
                }
            });

            assertThat(actual).isZero();
        }
    }
}
