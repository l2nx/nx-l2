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
import app.l2nx.engine.core.persistence.aggregate.Snapshot;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.model.GroundPlace;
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
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.RepetitionInfo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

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
    private final ItemHolding holding = new ItemHolding(() -> null, _ -> {});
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
        item.setHolder(holding);
        return item;
    }

    private ItemEntity row(Item item) {
        return ItemEntity.builder()
                .id(item.getPersistentId())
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
                    owned.add(Item.restoreStored(characterHandle, stored));
                    return items.take().rows(_ -> saved).values().iterator().next();
                }
            });
        }

        @Test
        void rows_shouldReuseTheSavedRow_whenNothingChanged() {
            final ItemEntity stored = full(EntityIds.next());

            assertThat(savedAgain(stored, stored)).isSameAs(stored);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("app.l2nx.highfive.character.repository.ItemsPartTest#itemColumns")
        void rows_shouldNotReuseTheSavedRow_whenTheColumnDiffers(RecordComponent column) {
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
            } else if (type == GroundPlace.class) {
                return GroundPlace.builder().x(1).y(2).z(3).build();
            }
            throw new IllegalArgumentException("Teach this test another value of " + type);
        }
    }

    static Stream<Named<RecordComponent>> itemColumns() {
        return Stream.of(ItemEntity.class.getRecordComponents()).map(column -> Named.of(column.getName(), column));
    }

    @Nested
    class Take {
        /** The writer builds the rows while the game goes on. */
        @Test
        void rows_shouldBeThoseOfTheMoment_whenTheCharacterChangesMeanwhile() {
            WorldLoopExtension.runInPass(() -> {
                final Item kept = stored();
                final Item given = stored();
                final UUID givenId = given.getPersistentId();
                owned.addAll(List.of(kept, given));
                kept.getVariables().set("visualId", 1);
                final Map<UUID, ItemEntity> expected = Map.of(
                        kept.getPersistentId(),
                        kept.toEntity(kept.getPersistentId(), characterId),
                        givenId,
                        given.toEntity(givenId, characterId));
                final Snapshot<UUID, ItemEntity> taken = items.take();

                kept.setCount(5);
                kept.getVariables().set("visualId", 2);
                owned.remove(given);
                ItemManager.destroyItem(ItemProcessType.DESTROY, given, null, null);
                owned.add(stored());

                assertThat(taken.rows(_ -> null)).isEqualTo(expected);
                assertThat(taken.keys()).isEqualTo(expected.keySet());
            });
        }
    }

    @Nested
    class Changes {
        @Test
        void changes_shouldHoldAReservedItem_asTheSaveBeforeItsValueTransactionNeedsIt() {
            final Diffed actual = WorldLoopExtension.callInPass(() -> {
                final Item arrows = stored();
                owned.add(arrows);
                WorldPartition.pendingItems().reserve(IntList.of(arrows.getObjectId()));
                try {
                    return new Diffed(arrows.getPersistentId(), part(List.of()).changes());
                } finally {
                    WorldPartition.pendingItems().release(IntList.of(arrows.getObjectId()));
                }
            });

            assertThat(actual.changes().inserts()).containsOnlyKeys(actual.itemId());
        }

        /** Two objects of one row share its handle, and the one that goes first releases it. */
        @Test
        void changes_shouldWriteItsOwnRow_whenAnotherObjectReleasedTheHandle() {
            final Diffed actual = WorldLoopExtension.callInPass(() -> {
                final Item arrows = stored();
                owned.add(arrows);
                final UUID arrowsId = arrows.getPersistentId();
                final AggregatePart<UUID, ItemEntity> part = part(List.of(row(arrows)));
                registry.release(arrows.getObjectId());

                arrows.setCount(5);

                return new Diffed(arrowsId, part.changes());
            });

            assertThat(actual.changes().inserts()).isEmpty();
            assertThat(actual.changes().deletes()).isEmpty();
            assertThat(actual.changes().updates()).containsOnlyKeys(actual.itemId());
        }

        @Test
        void changes_shouldDeleteTheRow_whenTheHeldItemWasDestroyed() {
            final Diffed actual = WorldLoopExtension.callInPass(() -> {
                final Item sword = stored();
                owned.add(sword);
                final UUID swordId = sword.getPersistentId();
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
                final UUID swordId = sword.getPersistentId();
                final AggregatePart<UUID, ItemEntity> giver = part(List.of(row(sword)));
                final ItemHolding receiverHolding = new ItemHolding(() -> null, _ -> {});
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

                sword.setHolder(new ItemHolding(() -> null, _ -> {}));

                return new Diffed(sword.getPersistentId(), part.changes());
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
                final GroundItem ground = mock(GroundItem.class);
                when(ground.item()).thenReturn(sword);
                when(ground.isSpawned()).thenReturn(true);
                holding.dropped(ground);
                final RowChanges<UUID, ItemEntity> onTheGround = part.changes();

                when(ground.isSpawned()).thenReturn(false);
                sword.setHolder(new ItemHolding(() -> null, _ -> {}));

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

    /** What a save asks before it builds a row: whether an item came, went or stores something else. */
    @Nested
    class AfterACommit {
        private AggregatePart<UUID, ItemEntity> savedWith(Item... held) {
            owned.addAll(List.of(held));
            final AggregatePart<UUID, ItemEntity> part =
                    part(Stream.of(held).map(ItemsPartTest.this::row).toList());
            part.committed(part.changes());
            return part;
        }

        @Test
        void changes_shouldBeThoseOfTheCommittedState_whileNothingChanged() {
            WorldLoopExtension.runInPass(() -> {
                final AggregatePart<UUID, ItemEntity> part = savedWith(stored(), stored());
                final Object committed = part.changes().state();

                assertThat(part.changes().state()).isSameAs(committed);
                assertThat(part.changes().isEmpty()).isTrue();
            });
        }

        @Test
        void changes_shouldHoldTheNewItem_whenOneIsExchangedForAnother() {
            WorldLoopExtension.runInPass(() -> {
                final Item given = stored();
                final Item received = stored();
                final AggregatePart<UUID, ItemEntity> part = savedWith(given);

                owned.set(0, received);
                given.setHolder(new ItemHolding(() -> null, _ -> {}));

                final RowChanges<UUID, ItemEntity> changes = part.changes();
                assertThat(changes.inserts()).containsOnlyKeys(received.getPersistentId());
                assertThat(changes.releases()).containsExactly(given.getPersistentId());
            });
        }

        @Test
        void changes_shouldDeleteTheRow_whenAnItemCameAndWasDestroyedSince() {
            WorldLoopExtension.runInPass(() -> {
                final AggregatePart<UUID, ItemEntity> part = savedWith(stored());
                final Item received = stored();
                final UUID receivedId = received.getPersistentId();

                ItemManager.destroyItem(ItemProcessType.DESTROY, received, null, null);

                assertThat(part.changes().deletes()).containsOnlyKeys(receivedId);
            });
        }
    }

    /** The snapshot of a save is needed until its commit, and not for as long as the character plays. */
    @Nested
    class SnapshotOfASave {
        private final Item sword = WorldLoopExtension.callInPass(ItemsPartTest.this::stored);
        private final AggregatePart<UUID, ItemEntity> part =
                WorldLoopExtension.callInPass(() -> part(List.of(row(sword))));

        private SnapshotOfASave() {
            owned.add(sword);
        }

        private static RowChanges<UUID, ItemEntity> written(RowChanges<UUID, ItemEntity> changes) {
            return changes.toBuilder()
                    .inserts(AnyOrder.nextVersions(changes.inserts()))
                    .updates(AnyOrder.nextVersions(changes.updates()))
                    .build();
        }

        private void assertHeld(Item... held) {
            assertThat(ReflectionTestUtils.getField(items, "diffed")).isEqualTo(List.of(held));
            final Snapshot<?, ?> taken = (Snapshot<?, ?>) ReflectionTestUtils.getField(items, "taken");
            assertThat(taken.keys()).hasSize(held.length);
        }

        @Test
        void committed_shouldLetTheSnapshotGo() {
            WorldLoopExtension.runInPass(() -> {
                sword.setCustomType1(5);

                part.committed(written(part.changes()));

                assertThat(sword.getVersion()).isEqualTo(2);
                assertHeld();
            });
        }

        @Test
        void changes_shouldKeepTheSnapshot_untilASaveIsCommitted() {
            WorldLoopExtension.runInPass(() -> {
                sword.setCustomType1(5);
                part.changes();

                assertHeld(sword);

                part.committed(written(part.changes()));
                assertThat(sword.getVersion()).isEqualTo(2);
                assertHeld();
            });
        }

        @Test
        void committed_shouldGiveTheVersion_whenTheNextChangesWereAskedForWhileTheSaveRan() {
            WorldLoopExtension.runInPass(() -> {
                sword.setCustomType1(5);
                final RowChanges<UUID, ItemEntity> running = part.changes();
                final Item received = stored();
                received.setVersion(0);
                owned.addFirst(received);
                part.changes();

                part.committed(written(running));

                assertThat(sword.getVersion()).isEqualTo(2);
                assertThat(received.getVersion()).isZero();
                part.committed(written(part.changes()));
                assertThat(sword.getVersion()).isEqualTo(2);
                assertThat(received.getVersion()).isOne();
            });
        }
    }

    /** Two characters that change, exchange, gain and destroy items and save whenever they like. */
    @Nested
    class AnyOrder {
        private static final int STEPS = 60;

        private final Map<UUID, ItemEntity> table = new HashMap<>();

        private final class Holder {
            private final UUID id = EntityIds.next();
            private final int handle = registry.handleOf(id);
            private final ItemHolding held = new ItemHolding(() -> null, _ -> {});
            private final List<Item> bag = new ArrayList<>();
            private final AggregatePart<UUID, ItemEntity> part = new ItemsPart(
                            id, () -> List.copyOf(bag), held, registry)
                    .part(List.of(), new NoWrites(), _ -> Map.of());
            private RowChanges<UUID, ItemEntity> running;

            private void give(Item item) {
                item.setOwnerId(handle);
                item.setHolder(held);
                bag.add(item);
            }

            private void startSave() {
                if (running == null) {
                    running = part.changes();
                }
            }

            private void endSave() {
                if (running == null) {
                    return;
                }
                running.updates()
                        .forEach((itemId, row) ->
                                assertThat(table.get(itemId).version()).isEqualTo(row.version()));
                final RowChanges<UUID, ItemEntity> written = running.toBuilder()
                        .inserts(nextVersions(running.inserts()))
                        .updates(nextVersions(running.updates()))
                        .build();
                table.putAll(written.inserts());
                table.putAll(written.updates());
                table.keySet().removeAll(written.deletes().keySet());
                part.committed(written);
                running = null;
            }
        }

        @RepeatedTest(200)
        void table_shouldEqualMemory_afterAnyOrderOfChangesAndSaves(RepetitionInfo repetition) {
            final Random random = new Random(repetition.getCurrentRepetition());
            WorldLoopExtension.runInPass(() -> {
                final List<Holder> holders = List.of(new Holder(), new Holder());
                for (int step = 1; step <= STEPS; step++) {
                    final int acting = random.nextInt(2);
                    act(random.nextInt(10), step, holders.get(acting), holders.get(1 - acting));
                }
                holders.forEach(Holder::endSave);
                holders.forEach(Holder::startSave);
                holders.forEach(Holder::endSave);

                final Map<UUID, ItemEntity> memory = new HashMap<>();
                holders.forEach(holder -> holder.bag.forEach(item -> {
                    final UUID itemId = item.getPersistentId();
                    memory.put(itemId, item.toEntity(itemId, holder.id));
                }));
                assertThat(table).isEqualTo(memory);
            });
        }

        private void act(int action, int value, Holder holder, Holder other) {
            if ((action == 0) || holder.bag.isEmpty()) {
                final Item created = new Item(registry.handleOf(EntityIds.next()), template);
                created.setItemLocation(ItemLocation.INVENTORY);
                holder.give(created);
                return;
            }
            final Item item = holder.bag.get(value % holder.bag.size());
            switch (action) {
                case 1 -> item.setCount(value);
                case 2 -> item.getVariables().set("visualId", value);
                case 3 -> {
                    holder.bag.remove(item);
                    ItemManager.destroyItem(ItemProcessType.DESTROY, item, null, null);
                }
                case 4 -> exchange(item, holder, other);
                case 5 -> Collections.reverse(holder.bag);
                // Asked whether there is something to save, also while a save runs.
                case 6 -> holder.part.changes();
                case 7 -> holder.startSave();
                default -> holder.endSave();
            }
        }

        /** Both are saved together and no save of either runs. */
        private void exchange(Item item, Holder holder, Holder other) {
            holder.endSave();
            other.endSave();
            holder.bag.remove(item);
            if (!other.bag.isEmpty()) {
                holder.give(other.bag.removeFirst());
            }
            other.give(item);
            holder.startSave();
            other.startSave();
            holder.endSave();
            other.endSave();
        }

        private static Map<UUID, ItemEntity> nextVersions(Map<UUID, ItemEntity> rows) {
            final Map<UUID, ItemEntity> written = new HashMap<>();
            rows.forEach((id, row) ->
                    written.put(id, row.toBuilder().version(row.version() + 1).build()));
            return written;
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
                LiveItems.add(sold);
                try {
                    items.committed(Map.of(), Set.of(sold.getPersistentId()));
                    return sold.getVersion();
                } finally {
                    LiveItems.remove(sold);
                }
            });

            assertThat(actual).isZero();
        }
    }
}
