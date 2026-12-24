/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.item;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.GroundPlace;
import app.l2nx.highfive.repository.item.model.ItemAugmentation;
import app.l2nx.highfive.repository.item.model.ItemElemental;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.item.model.LotteryTicket;
import app.l2nx.highfive.repository.pet.PetRepository;
import app.l2nx.highfive.repository.pet.model.PetEntity;
import app.l2nx.highfive.repository.pet.model.PetSkillSave;
import java.lang.reflect.RecordComponent;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import javax.sql.DataSource;
import net.ttddyy.dsproxy.support.ProxyDataSourceBuilder;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;

class ItemRepositoryTest extends RepositoryTest {
    private static final int SWORD = 1;
    private static final int ADENA = 57;

    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final ItemRepository repository = new ItemRepository(
            JDBC,
            new NamedParameterJdbcTemplate(JDBC_TEMPLATE),
            registry,
            DATA.template(),
            new PetRepository(JDBC, registry));

    @Nested
    class FindOwned {
        @Test
        void findOwned_shouldReadEveryItemAsItWasSaved_withItsChildren() {
            final UUID owner = insertCharacter();
            final ItemEntity weapon = repository.save(entity(owner, 0).toBuilder()
                    .augmentation(new ItemAugmentation(12_345))
                    .elementals(Set.of(elemental(0, 150), elemental(2, 30)))
                    .transmogId(6)
                    .build());
            final ItemEntity collar = repository.save(
                    entity(owner, 0).toBuilder().locationSlot(1).pet(pet()).build());
            final ItemEntity plain =
                    repository.save(entity(owner, 0).toBuilder().locationSlot(2).build());

            final List<ItemEntity> actual = repository.findOwned(owner, Set.of(ItemLocation.INVENTORY));

            assertThat(actual).containsExactlyInAnyOrder(weapon, collar, plain);
        }

        @Test
        void findOwned_shouldReadTheAskedLocationsOnly_unslottedFirstThenBySlot() {
            final UUID owner = insertCharacter();
            final UUID carried = insertItem(owner, ADENA, ItemLocation.INVENTORY, 2, null);
            final UUID equipped = insertItem(owner, SWORD, ItemLocation.PAPERDOLL, 1, null);
            final UUID inPet = insertItem(owner, ADENA, ItemLocation.PET, null, null);
            insertItem(owner, ADENA, ItemLocation.WAREHOUSE, null, null);

            final List<ItemEntity> actual = repository.findOwned(
                    owner, Set.of(ItemLocation.INVENTORY, ItemLocation.PAPERDOLL, ItemLocation.PET));

            assertThat(actual).extracting(ItemEntity::id).containsExactly(inPet, equipped, carried);
        }

        /** They are held for as long as the player plays. */
        @Test
        void findOwned_shouldGiveAllRowsTheSameOwnerObject() {
            final UUID owner = insertCharacter();
            insertItem(owner, ADENA, 1_000);
            insertItem(owner, SWORD, ItemLocation.INVENTORY, 1, null);

            final List<ItemEntity> actual = repository.findOwned(owner, Set.of(ItemLocation.INVENTORY));

            assertThat(actual).hasSize(2);
            assertThat(actual.getFirst().ownerId())
                    .isEqualTo(owner)
                    .isSameAs(actual.getLast().ownerId());
        }

        @Test
        void findOwned_shouldAllocateNoHandle() {
            final UUID owner = insertCharacter();
            insertItem(owner, ADENA, 1_000);
            final int allocatedBefore = registry.allocatedCount();

            repository.findOwned(owner, Set.of(ItemLocation.INVENTORY));

            assertThat(registry.allocatedCount()).isEqualTo(allocatedBefore);
        }
    }

    @Nested
    class FindAnyOwner {
        @Test
        void findAnyOwner_shouldReturnOwnerHandle() {
            final UUID owner = insertCharacter();
            final int template = uniqueTemplate();
            insertItem(owner, template, ItemLocation.INVENTORY, 0, null);

            assertThat(repository.findAnyOwner(template)).contains(handle(owner));
        }

        @Test
        void findAnyOwner_shouldBeEmpty_whenOnlyAttachedToMail() {
            final int template = uniqueTemplate();
            insertItem(null, template, ItemLocation.MAIL, null, insertMail(insertCharacter()));

            assertThat(repository.findAnyOwner(template)).isEmpty();
        }
    }

    @Nested
    class FindLotteryTickets {
        @Test
        void findLotteryTickets_shouldReturnNumbersOfTheLottery() {
            final int ticket = uniqueTemplate();
            final UUID owner = insertCharacter();
            final UUID item = insertItem(owner, ticket, ItemLocation.INVENTORY, 0, null);
            insertItem(owner, ticket, ItemLocation.INVENTORY, 1, null);
            JDBC.sql("UPDATE items SET custom_type1 = 12, enchant_level = 5, custom_type2 = 9 WHERE id = ?")
                    .param(item)
                    .update();

            final List<LotteryTicket> actual = repository.findLotteryTickets(ticket, 12);

            assertThat(actual)
                    .containsExactly(LotteryTicket.builder()
                            .enchantLevel(5)
                            .customType2(9)
                            .build());
        }
    }

    @Nested
    class UnequipAll {
        @Test
        void unequipAll_shouldMoveOnlyEquippedItemsToInventory() {
            final UUID owner = insertCharacter();
            final UUID equipped = insertItem(owner, SWORD, ItemLocation.PAPERDOLL, 6, null);
            final UUID stored = insertItem(owner, ADENA, ItemLocation.WAREHOUSE, null, null);

            repository.unequipAll(handle(owner));

            assertThat(storedItem(handle(equipped)))
                    .containsEntry("location", "INVENTORY")
                    .containsEntry("location_slot", 6);
            assertThat(storedItem(handle(stored))).containsEntry("location", "WAREHOUSE");
        }

        @Test
        void unequipAll_shouldBumpTheVersionOfTheMovedRowsOnly() {
            final UUID owner = insertCharacter();
            final UUID equipped = insertItem(owner, SWORD, ItemLocation.PAPERDOLL, 6, null);
            final UUID carried = insertItem(owner, ADENA, ItemLocation.INVENTORY, 1, null);

            repository.unequipAll(handle(owner));

            assertThat(version(equipped)).isEqualTo(2);
            assertThat(version(carried)).isOne();
        }
    }

    @Nested
    class Save {
        @Test
        void save_shouldInsertVersionOne_whenTheItemWasCreatedInMemory() {
            final ItemEntity item = entity(insertCharacter(), 0);

            final ItemEntity actual = repository.save(item);

            assertThat(actual.version()).isOne();
            assertThat(version(item.id())).isOne();
        }

        @Test
        void save_shouldUpdateAndBumpTheVersion_whenTheItemWasRead() {
            final UUID owner = insertCharacter();
            final UUID stored = insertItem(owner, ADENA, ItemLocation.INVENTORY, 0, null);

            final ItemEntity actual = repository.save(
                    entity(owner, 1).toBuilder().id(stored).count(7).build());

            assertThat(actual.version()).isEqualTo(2);
            assertThat(version(stored)).isEqualTo(2);
            assertThat(storedItem(handle(stored))).containsEntry("count", 7L);
        }

        @Test
        void save_shouldThrowAndLeaveTheRow_whenTheVersionIsStale() {
            final UUID owner = insertCharacter();
            final UUID stored = insertItem(owner, ADENA, ItemLocation.INVENTORY, 0, null);
            JDBC.sql("UPDATE items SET count = 5, version = version + 1 WHERE id = ?")
                    .param(stored)
                    .update();
            final ItemEntity stale =
                    entity(owner, 1).toBuilder().id(stored).count(7).build();

            assertThatThrownBy(() -> repository.save(stale)).isInstanceOf(OptimisticLockingFailureException.class);
            assertThat(storedItem(handle(stored))).containsEntry("count", 5L);
        }

        @Test
        void save_shouldRewriteTheChildrenWithTheItem_andFindThemWithIt() {
            final ItemEntity item = entity(insertCharacter(), 0).toBuilder()
                    .augmentation(new ItemAugmentation(12_345))
                    .elementals(Set.of(elemental(0, 150), elemental(2, 30)))
                    .transmogId(6)
                    .build();
            final ItemEntity changed = repository.save(item).toBuilder()
                    .augmentation(null)
                    .elementals(Set.of(elemental(2, 40)))
                    .transmogId(7)
                    .build();

            repository.save(changed);

            assertThat(DATA.template().findById(item.id(), ItemEntity.class))
                    .isEqualTo(changed.toBuilder().version(2).build());
        }
    }

    @Nested
    @ResourceLock("ground_items")
    class Update {
        private final List<String> statements = new ArrayList<>();
        private final DataSource counted = ProxyDataSourceBuilder.create(DATA_SOURCE)
                .afterQuery((_, queries) ->
                        statements.add(queries.getFirst().getQuery().strip()))
                .build();
        private final ItemRepository counting = new ItemRepository(
                JdbcClient.create(counted),
                new NamedParameterJdbcTemplate(counted),
                registry,
                SpringDataJdbc.over(counted).template(),
                new PetRepository(JdbcClient.create(counted), registry));

        @Test
        void update_shouldWriteAllCountsInOneStatement_andTouchNoTableBesideTheItems() {
            final UUID owner = insertCharacter();
            final List<ItemEntity> stored = new ArrayList<>();
            for (int i = 0; i < 100; i++) {
                stored.add(repository.save(withChildren(owner)));
            }
            final List<ItemEntity> changed = stored.stream()
                    .map(item -> item.toBuilder().count(item.count() + 1).build())
                    .toList();

            final List<ItemEntity> actual = counting.update(changed, stored);

            assertThat(statements).singleElement().asString().startsWith("UPDATE items");
            assertThat(actual)
                    .isEqualTo(changed.stream()
                            .map(item -> item.toBuilder().version(2).build())
                            .toList());
            assertThat(repository.findHeld(Set.of(owner), Set.of())).containsExactlyInAnyOrderElementsOf(actual);
        }

        /**
         * The statement names its columns by hand, and so does the comparison of the children: a part that is added to the record
         * and forgotten there would be lost in silence.
         */
        @ParameterizedTest(name = "{0}")
        @MethodSource("parts")
        void update_shouldWriteEveryPartOfTheItem(String part) throws ReflectiveOperationException {
            final ItemEntity stored = repository.save(entity(insertCharacter(), 0));

            final ItemEntity changed = allowed(with(stored, part));
            assertThat(changed).as("%s has another value", part).isNotEqualTo(stored);
            final ItemEntity written =
                    repository.update(List.of(changed), List.of(stored)).getFirst();
            assertThat(repository.find(stored.id()))
                    .contains(changed.toBuilder().version(2).build());

            final ItemEntity back = stored.toBuilder().version(2).build();
            repository.update(List.of(back), List.of(written));
            assertThat(repository.find(stored.id()))
                    .contains(back.toBuilder().version(3).build());
        }

        /** All that is stored, found in the record. */
        static Stream<String> parts() {
            return Stream.of(ItemEntity.class.getRecordComponents())
                    .filter(component ->
                            Stream.of(Id.class, Version.class).noneMatch(component.getAccessor()::isAnnotationPresent))
                    .map(RecordComponent::getName);
        }

        private static ItemEntity with(ItemEntity item, String part) throws ReflectiveOperationException {
            final RecordComponent[] components = ItemEntity.class.getRecordComponents();
            final Object[] values = new Object[components.length];
            for (int i = 0; i < components.length; i++) {
                final Object value = components[i].getAccessor().invoke(item);
                values[i] = components[i].getName().equals(part) ? another(components[i], value) : value;
            }
            return (ItemEntity) ItemEntity.class.getDeclaredConstructors()[0].newInstance(values);
        }

        private static Object another(RecordComponent part, Object value) {
            final Class<?> type = part.getType();
            if (type == UUID.class) {
                return part.getName().equals("mailId") ? insertMail(insertCharacter()) : insertCharacter();
            }
            if (type == int.class || type == Integer.class) {
                return value == null ? 7 : (int) value + 1;
            }
            if (type == long.class) {
                return (long) value + 1;
            }
            if (type == Instant.class) {
                return NOW;
            }
            if (type == ItemLocation.class) {
                return ItemLocation.PAPERDOLL;
            }
            return switch (part.getName()) {
                case "augmentation" -> new ItemAugmentation(12_345);
                case "elementals" -> Set.of(elemental(0, 150));
                case "pet" -> pet();
                case "ground" -> new GroundPlace(1, 2, 3, NOW, new UUID(7, 7));
                default -> throw new AssertionError("Give the test another value for " + part);
            };
        }

        /** What is in a mail or on the ground has no owner and no slot. */
        private static ItemEntity allowed(ItemEntity item) {
            final ItemLocation place;
            if (item.mailId() != null) {
                place = ItemLocation.MAIL;
            } else if (item.ground() != null) {
                place = ItemLocation.VOID;
            } else {
                return item;
            }
            return item.toBuilder()
                    .ownerId(null)
                    .location(place)
                    .locationSlot(null)
                    .build();
        }

        @Test
        void update_shouldRewriteTheChildren_onlyOfTheItemWhoseChildrenChanged() {
            final UUID owner = insertCharacter();
            final List<ItemEntity> stored =
                    List.of(repository.save(withChildren(owner)), repository.save(withChildren(owner)));
            final List<ItemEntity> changed = List.of(
                    stored.getFirst().toBuilder()
                            .augmentation(null)
                            .elementals(Set.of(elemental(2, 40)))
                            .build(),
                    stored.getLast().toBuilder().count(9).build());

            final List<ItemEntity> actual = repository.update(changed, stored);

            assertThat(actual).extracting(ItemEntity::version).containsExactly(2L, 2L);
            assertThat(repository.findHeld(Set.of(owner), Set.of())).containsExactlyInAnyOrderElementsOf(actual);
        }

        @Test
        void update_shouldClearTheTablesBesideOnce_forAllItemsWhoseChildrenChanged() {
            final UUID owner = insertCharacter();
            final List<ItemEntity> stored = new ArrayList<>();
            for (int i = 0; i < 20; i++) {
                stored.add(repository.save(withChildren(owner)));
            }
            final List<ItemEntity> changed = stored.stream()
                    .map(item -> item.toBuilder().augmentation(null).build())
                    .toList();

            final List<ItemEntity> actual = counting.update(changed, stored);

            assertThat(statements.stream().filter(sql -> sql.startsWith("DELETE FROM \"item_augmentations\"")))
                    .hasSize(1);
            assertThat(repository.findHeld(Set.of(owner), Set.of())).containsExactlyInAnyOrderElementsOf(actual);
        }

        @Test
        void update_shouldFailAndNameTheItem_whenAnotherWriteHasMovedOneOfThem() {
            final UUID owner = insertCharacter();
            final List<ItemEntity> stored =
                    List.of(repository.save(withChildren(owner)), repository.save(withChildren(owner)));
            JDBC.sql("UPDATE items SET version = version + 1 WHERE id = ?")
                    .param(stored.getLast().id())
                    .update();
            final List<ItemEntity> changed = stored.stream()
                    .map(item -> item.toBuilder().count(9).build())
                    .toList();

            assertThatThrownBy(() -> repository.update(changed, stored))
                    .isInstanceOf(OptimisticLockingFailureException.class)
                    .hasMessageContaining(stored.getLast().id().toString());
        }

        private ItemEntity withChildren(UUID owner) {
            return entity(owner, 0).toBuilder()
                    .augmentation(new ItemAugmentation(12_345))
                    .elementals(Set.of(elemental(0, 150)))
                    .build();
        }
    }

    @Nested
    @ResourceLock("ground_items")
    class DeleteVoid {
        @Test
        void deleteVoidWithoutPlace_shouldDeleteTheRowsOfDroppedItemsOnly() {
            final UUID dropped = insertItem(null, SWORD, ItemLocation.VOID, null, null);
            final UUID held = insertItem(insertCharacter(), SWORD, ItemLocation.INVENTORY, 0, null);
            final UUID inMail = insertItem(null, SWORD, ItemLocation.MAIL, null, insertMail(insertCharacter()));

            repository.deleteVoidWithoutPlace();

            assertThat(JDBC.sql("SELECT id FROM items WHERE id IN (?, ?, ?)")
                            .params(dropped, held, inMail)
                            .query(UUID.class)
                            .list())
                    .containsExactlyInAnyOrder(held, inMail);
        }

        @Test
        void deleteVoidWithoutPlace_shouldKeepTheRowsTheGroundGetsBack() {
            final UUID saved = insertItem(null, SWORD, ItemLocation.VOID, null, null);
            final UUID lost = insertItem(null, SWORD, ItemLocation.VOID, null, null);
            final UUID dropper = UUID.randomUUID();
            lay(saved, null, dropper);

            repository.deleteVoidWithoutPlace();

            assertThat(onGround())
                    .filteredOn(item -> item.id().equals(saved))
                    .extracting(ItemEntity::ground)
                    .containsExactly(GroundPlace.builder()
                            .x(1)
                            .y(2)
                            .z(3)
                            .droppedBy(dropper)
                            .build());
            assertThat(count("SELECT count(*) FROM items WHERE id = ?", lost)).isZero();
        }

        @Test
        void deleteLeftByMonsters_shouldKeepWhatPlayersLaidDown() {
            final UUID ofAPlayer = insertItem(null, SWORD, ItemLocation.VOID, null, null);
            final UUID ofAMonster = insertItem(null, SWORD, ItemLocation.VOID, null, null);
            lay(ofAPlayer, NOW, UUID.randomUUID());
            lay(ofAMonster, NOW, null);

            repository.deleteLeftByMonsters();

            assertThat(onGround())
                    .extracting(ItemEntity::id)
                    .contains(ofAPlayer)
                    .doesNotContain(ofAMonster);
        }

        @Test
        void deleteLaidDownBefore_shouldDeleteOnlyWhatHasRunOutOfPlayers() {
            final UUID dropper = UUID.randomUUID();
            final UUID old = insertItem(null, SWORD, ItemLocation.VOID, null, null);
            final UUID exempt = insertItem(null, SWORD, ItemLocation.VOID, null, null);
            final UUID recent = insertItem(null, SWORD, ItemLocation.VOID, null, null);
            final UUID ofAMonster = insertItem(null, SWORD, ItemLocation.VOID, null, null);
            final UUID spared = insertItem(null, ADENA, ItemLocation.VOID, null, null);
            lay(old, NOW.minusSeconds(1), dropper);
            lay(exempt, null, dropper);
            lay(recent, NOW, dropper);
            lay(ofAMonster, NOW.minusSeconds(1), null);
            lay(spared, NOW.minusSeconds(1), dropper);

            repository.deleteLaidDownBefore(NOW, Set.of(ADENA));

            assertThat(onGround())
                    .extracting(ItemEntity::id)
                    .contains(exempt, recent, ofAMonster, spared)
                    .doesNotContain(old);
        }

        private List<ItemEntity> onGround() {
            final List<ItemEntity> onGround = new ArrayList<>();
            repository.readOnGround(onGround::addAll);
            return onGround;
        }

        private void lay(UUID item, Instant droppedAt, UUID dropper) {
            JDBC.sql("INSERT INTO ground_items (item_id, x, y, z, dropped_at, dropped_by) VALUES (?, 1, 2, 3, ?, ?)")
                    .param(1, item)
                    .param(2, droppedAt == null ? null : JdbcTimes.utc(droppedAt), Types.TIMESTAMP_WITH_TIMEZONE)
                    .param(3, dropper, Types.OTHER)
                    .update();
        }
    }

    @Nested
    class DeleteByOwner {
        @Test
        void deleteByOwner_shouldRemoveEveryItemOfTheOwner() {
            final UUID owner = insertCharacter();
            final UUID other = insertItem(insertCharacter(), ADENA, 1);
            insertItem(owner, ADENA, 1);
            insertItem(owner, ADENA, ItemLocation.WAREHOUSE, null, null);

            repository.deleteByOwner(handle(owner));

            assertThat(count("SELECT count(*) FROM items WHERE owner_id = ?", owner))
                    .isZero();
            assertThat(count("SELECT count(*) FROM items WHERE id = ?", other)).isOne();
        }

        @Test
        void deleteByOwner_shouldReturnHandlesOfDeletedItemsInUse() {
            final UUID owner = insertCharacter();
            final int loaded = handle(insertItem(owner, ADENA, 1));
            final UUID neverLoaded = insertItem(owner, ADENA, 1);

            final List<Integer> actual = repository.deleteByOwner(handle(owner));

            assertThat(actual).containsExactly(loaded);
            assertThat(registry.findHandle(neverLoaded)).isEmpty();
        }

        @Test
        void deleteByOwner_shouldRemoveOnlyTheTemplateAndCount() {
            final UUID owner = insertCharacter();
            final int template = uniqueTemplate();
            insertItem(owner, template, 1);
            final UUID kept = insertItem(owner, ADENA, 1);

            final int actual = repository.deleteByOwner(owner, template);

            assertThat(actual).isOne();
            assertThat(count("SELECT count(*) FROM items WHERE owner_id = ?", owner))
                    .isOne();
            assertThat(count("SELECT count(*) FROM items WHERE id = ?", kept)).isOne();
        }
    }

    @Nested
    class DeleteByItemId {
        @Test
        void deleteByItemIdExcept_shouldKeepOnlyTheGivenItems() {
            final int template = uniqueTemplate();
            final UUID owner = insertCharacter();
            final UUID kept = insertItem(owner, template, 1);
            insertItem(owner, template, 1);
            insertItem(insertClan(), template, 1);

            repository.deleteByItemIdExcept(template, List.of(handle(kept)), List.of());

            assertThat(count("SELECT count(*) FROM items WHERE item_template_id = ?", template))
                    .isOne();
            assertThat(count("SELECT count(*) FROM items WHERE id = ?", kept)).isOne();
        }

        @Test
        void deleteByItemIdExcept_shouldRemoveTheTemplate_whenNothingIsKept() {
            final int template = uniqueTemplate();
            insertItem(insertCharacter(), template, 1);

            repository.deleteByItemIdExcept(template, List.of(), List.of());

            assertThat(count("SELECT count(*) FROM items WHERE item_template_id = ?", template))
                    .isZero();
        }

        @Test
        void deleteByItemIdExcept_shouldKeepTheRowsOfTheKeptOwners_andTheRowsInMail() {
            final int template = uniqueTemplate();
            final UUID keptOwner = insertCharacter();
            final UUID kept = insertItem(keptOwner, template, 1);
            insertItem(insertCharacter(), template, 1);
            final UUID inMail = insertItem(null, template, ItemLocation.MAIL, null, insertMail(insertCharacter()));

            repository.deleteByItemIdExcept(template, List.of(), Set.of(keptOwner));

            assertThat(JDBC.sql("SELECT id FROM items WHERE item_template_id = ?")
                            .param(template)
                            .query(UUID.class)
                            .list())
                    .containsExactlyInAnyOrder(kept, inMail);
        }

        @Test
        void deleteOfOwnerByItemIdExcept_shouldDeleteOnlyThatOwnersRows_exceptTheKeptItems() {
            final int template = uniqueTemplate();
            final UUID owner = insertCharacter();
            final UUID kept = insertItem(owner, template, 1);
            insertItem(owner, template, 1);
            final UUID other = insertItem(insertCharacter(), template, 1);
            final UUID otherTemplate = insertItem(owner, uniqueTemplate(), 1);

            repository.deleteOfOwnerByItemIdExcept(template, owner, List.of(handle(kept)));

            assertThat(JDBC.sql("SELECT id FROM items WHERE item_template_id = ? OR id = ?")
                            .param(template)
                            .param(otherTemplate)
                            .query(UUID.class)
                            .list())
                    .containsExactlyInAnyOrder(kept, other, otherTemplate);
        }
    }

    @Nested
    class FindOwnersOfTemplate {
        @Test
        void findOwnersOfTemplates_shouldGiveOnlyTheAskedOwnersThatHaveTheTemplate() {
            final int template = uniqueTemplate();
            final UUID holder = insertCharacter();
            final UUID other = insertCharacter();
            final UUID notAsked = insertCharacter();
            insertItem(holder, template, 1);
            insertItem(holder, template, 1);
            insertItem(other, ADENA, 1);
            insertItem(notAsked, template, 1);

            assertThat(repository.findOwnersOfTemplates(List.of(template), Set.of(holder, other)))
                    .containsExactly(holder);
            assertThat(repository.findOwnersOfTemplates(List.of(template), Set.of()))
                    .isEmpty();
        }
    }

    @Nested
    class DeleteExceptStaff {
        @Test
        void deleteExceptStaff_shouldKeepItemsOfStaffAndTheRowsInMail() {
            final int template = uniqueTemplate();
            final UUID staff = insertCharacter();
            JDBC.sql("UPDATE characters SET access_level = 100 WHERE id = ?")
                    .param(staff)
                    .update();
            final UUID kept = insertItem(staff, template, 1);
            insertItem(insertCharacter(), template, 1);
            insertItem(insertClan(), template, 1);
            final UUID inMail = insertItem(null, template, ItemLocation.MAIL, null, insertMail(insertCharacter()));
            final UUID otherTemplate = insertItem(insertCharacter(), ADENA, 1);

            repository.deleteExceptStaff(List.of(template, uniqueTemplate()));

            assertThat(JDBC.sql("SELECT id FROM items WHERE item_template_id = ?")
                            .param(template)
                            .query(UUID.class)
                            .list())
                    .containsExactlyInAnyOrder(kept, inMail);
            assertThat(count("SELECT count(*) FROM items WHERE id = ?", otherTemplate))
                    .isOne();
        }

        @Test
        void deleteExceptStaff_shouldSpareTheKeptOwnersAndTheRowsInMail() {
            final int template = uniqueTemplate();
            final UUID busy = insertCharacter();
            final UUID kept = insertItem(busy, template, 1);
            insertItem(insertCharacter(), template, 1);
            final UUID inMail = insertItem(null, template, ItemLocation.MAIL, null, insertMail(insertCharacter()));

            repository.deleteExceptStaff(List.of(template), Set.of(busy));

            assertThat(JDBC.sql("SELECT id FROM items WHERE item_template_id = ?")
                            .param(template)
                            .query(UUID.class)
                            .list())
                    .containsExactlyInAnyOrder(kept, inMail);
        }

        @Test
        void deleteOfOwnerExceptStaff_shouldDeleteTheItemsOfOneOwner() {
            final int template = uniqueTemplate();
            final UUID owner = insertCharacter();
            insertItem(owner, template, 1);
            final UUID other = insertItem(insertCharacter(), template, 1);

            repository.deleteOfOwnerExceptStaff(List.of(template), owner);

            assertThat(JDBC.sql("SELECT id FROM items WHERE item_template_id = ?")
                            .param(template)
                            .query(UUID.class)
                            .list())
                    .containsExactly(other);
        }

        @Test
        void deleteExceptStaff_shouldDoNothing_whenNoTemplates() {
            final UUID item = insertItem(insertCharacter(), ADENA, 1);

            repository.deleteExceptStaff(List.of());

            assertThat(count("SELECT count(*) FROM items WHERE id = ?", item)).isOne();
        }
    }

    private int handle(UUID id) {
        return registry.handleOf(id);
    }

    private static ItemEntity entity(UUID owner, long version) {
        return ItemEntity.builder()
                .id(EntityIds.next())
                .ownerId(owner)
                .itemTemplateId(SWORD)
                .count(1)
                .location(ItemLocation.INVENTORY)
                .locationSlot(0)
                .enchantLevel(0)
                .customType1(0)
                .customType2(0)
                .version(version)
                .build();
    }

    private static PetEntity pet() {
        return PetEntity.builder()
                .name("Rex")
                .level(5)
                .currentHp(100)
                .currentMp(50)
                .exp(1_000)
                .sp(10)
                .fed(70)
                .skillSaves(List.of(
                        PetSkillSave.builder()
                                .skillId(1_040)
                                .skillLevel(3)
                                .endsAtGameMs(90_000L)
                                .tickOriginGameMs(10_000)
                                .build(),
                        PetSkillSave.builder()
                                .skillId(1_068)
                                .skillLevel(1)
                                .tickOriginGameMs(20_000)
                                .build()))
                .build();
    }

    private static ItemElemental elemental(int element, int value) {
        return ItemElemental.builder().element((byte) element).value(value).build();
    }

    private static long version(UUID itemId) {
        return JDBC.sql("SELECT version FROM items WHERE id = ?")
                .param(itemId)
                .query(Long.class)
                .single();
    }

    private Map<String, Object> storedItem(int objectId) {
        return JDBC.sql("""
            SELECT owner_id, item_template_id, count, location, location_slot, mail_id, mana_left, expires_at
            FROM items
            WHERE id = ?\
            """).param(registry.assignId(objectId)).query().singleRow();
    }

    private static int count(String sql, Object param) {
        return JDBC.sql(sql).param(param).query(Integer.class).single();
    }

    private static int uniqueTemplate() {
        return 100_000 + (int) (EntityIds.next().getLeastSignificantBits() & 0xFFFFF);
    }

    private static UUID insertItem(UUID owner, int template, ItemLocation location, Integer slot, UUID mail) {
        final UUID id = EntityIds.next();
        JDBC.sql("""
            INSERT INTO items (
                id, owner_id, item_template_id, count, enchant_level, location, location_slot, mail_id,
                custom_type1, custom_type2)
            VALUES (?, ?, ?, 1, 0, ?, ?, ?, 0, 0)\
            """)
                .param(id)
                .param(owner)
                .param(template)
                .param(location.name())
                .param(slot)
                .param(mail)
                .update();
        return id;
    }

    static UUID insertMail(UUID receiver) {
        final UUID id = EntityIds.next();
        JDBC.sql("""
            INSERT INTO mails (id, type, receiver_id, receiver_name, subject, attachments, sent_at, expires_at)
            VALUES (?, 'SYSTEM', ?, 'receiver', 'subject', 'ATTACHED', ?, ?)\
            """)
                .param(id)
                .param(receiver)
                .param(JdbcTimes.utc(NOW))
                .param(JdbcTimes.utc(NOW))
                .update();
        return id;
    }
}
