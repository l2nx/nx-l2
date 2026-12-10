/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.item;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.ItemAugmentation;
import app.l2nx.highfive.repository.item.model.ItemElemental;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.item.model.ItemRow;
import app.l2nx.highfive.repository.item.model.ItemVariable;
import app.l2nx.highfive.repository.item.model.LotteryTicket;
import app.l2nx.highfive.repository.pet.PetRepository;
import app.l2nx.highfive.repository.pet.model.PetEntity;
import app.l2nx.highfive.repository.pet.model.PetSkillSave;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;

class ItemRepositoryTest extends RepositoryTest {
    private static final int SWORD = 1;
    private static final int ADENA = 57;

    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final ItemRepository repository =
            new ItemRepository(JDBC, registry, DATA.template(), new PetRepository(JDBC, registry));

    @Nested
    class FindByOwnerAndLocations {
        @Test
        void findByOwner_shouldReturnBaseAndEquipLocationsInSlotOrder() {
            final UUID owner = insertCharacter();
            final UUID equipped = insertItem(owner, SWORD, ItemLocation.PAPERDOLL, 1, null);
            final UUID carried = insertItem(owner, ADENA, ItemLocation.INVENTORY, 2, null);
            insertItem(owner, ADENA, ItemLocation.WAREHOUSE, null, null);

            final List<ItemRow> actual =
                    repository.findByOwner(handle(owner), ItemLocation.INVENTORY, ItemLocation.PAPERDOLL);

            assertThat(actual).extracting(ItemRow::objectId).containsExactly(handle(equipped), handle(carried));
        }

        @Test
        void findByOwner_shouldListUnslottedPetItemsFirst() {
            final UUID owner = insertCharacter();
            final UUID equipped = insertItem(owner, SWORD, ItemLocation.PET_EQUIP, 0, null);
            final UUID carried = insertItem(owner, ADENA, ItemLocation.PET, null, null);

            final List<ItemRow> actual =
                    repository.findByOwner(handle(owner), ItemLocation.PET, ItemLocation.PET_EQUIP);

            assertThat(actual).extracting(ItemRow::objectId).containsExactly(handle(carried), handle(equipped));
        }

        @Test
        void findByOwner_shouldMapNullsToLegacySentinels() {
            final UUID owner = insertCharacter();
            final UUID item = insertItem(owner, SWORD, ItemLocation.INVENTORY, 4, null);

            final ItemRow actual = repository
                    .findByOwner(handle(owner), ItemLocation.INVENTORY, ItemLocation.PAPERDOLL)
                    .getFirst();

            assertThat(actual)
                    .isEqualTo(ItemRow.builder()
                            .objectId(handle(item))
                            .itemId(SWORD)
                            .count(1)
                            .location(ItemLocation.INVENTORY)
                            .locationSlot(4)
                            .enchantLevel(0)
                            .customType1(0)
                            .customType2(0)
                            .mana(-1)
                            .expiresAt(null)
                            .version(1)
                            .build());
        }

        @Test
        void findByOwner_shouldReadManaAndExpiry() {
            final UUID owner = insertCharacter();
            final UUID item = insertItem(owner, SWORD, ItemLocation.INVENTORY, 0, null);
            JDBC.sql("UPDATE items SET mana_left = 30, expires_at = ? WHERE id = ?")
                    .param(JdbcTimes.utc(NOW))
                    .param(item)
                    .update();

            final ItemRow actual = repository
                    .findByOwner(handle(owner), ItemLocation.INVENTORY, ItemLocation.PAPERDOLL)
                    .getFirst();

            assertThat(actual).extracting(ItemRow::mana, ItemRow::expiresAt).containsExactly(30, NOW);
        }
    }

    @Nested
    class FindByOwnerAndLocation {
        @Test
        void findByOwner_shouldReturnLocationOnlyWithSlotZero() {
            final UUID clan = insertClan();
            final UUID item = insertItem(clan, ADENA, ItemLocation.CLANWH, null, null);
            insertItem(clan, ADENA, ItemLocation.WAREHOUSE, null, null);

            final List<ItemRow> actual = repository.findByOwner(handle(clan), ItemLocation.CLANWH);

            assertThat(actual)
                    .extracting(ItemRow::objectId, ItemRow::locationSlot)
                    .containsExactly(tuple(handle(item), 0));
        }
    }

    @Nested
    class FindOwned {
        @Test
        void findOwned_shouldReadEveryItemAsItWasSaved_withItsChildren() {
            final UUID owner = insertCharacter();
            final ItemEntity weapon = repository.save(entity(owner, 0).toBuilder()
                    .augmentation(new ItemAugmentation(12_345))
                    .elementals(Set.of(elemental(0, 150), elemental(2, 30)))
                    .variables(Set.of(
                            ItemVariable.builder()
                                    .name("transmogId")
                                    .content("6")
                                    .build(),
                            ItemVariable.builder().name("bound").content("1").build()))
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
                    .variables(Set.of(
                            ItemVariable.builder()
                                    .name("transmogId")
                                    .content("6")
                                    .build(),
                            ItemVariable.builder().name("bound").content("1").build()))
                    .build();
            final ItemEntity changed = repository.save(item).toBuilder()
                    .augmentation(null)
                    .elementals(Set.of(elemental(2, 40)))
                    .variables(Set.of(ItemVariable.builder()
                            .name("transmogId")
                            .content("7")
                            .build()))
                    .build();

            repository.save(changed);

            assertThat(DATA.template().findById(item.id(), ItemEntity.class))
                    .isEqualTo(changed.toBuilder().version(2).build());
        }
    }

    @Nested
    class DeleteVoid {
        @Test
        void deleteVoid_shouldDeleteTheRowsOfDroppedItemsOnly() {
            final UUID dropped = insertItem(null, SWORD, ItemLocation.VOID, null, null);
            final UUID held = insertItem(insertCharacter(), SWORD, ItemLocation.INVENTORY, 0, null);
            final UUID inMail = insertItem(null, SWORD, ItemLocation.MAIL, null, insertMail(insertCharacter()));

            repository.deleteVoid();

            assertThat(JDBC.sql("SELECT id FROM items WHERE id IN (?, ?, ?)")
                            .params(dropped, held, inMail)
                            .query(UUID.class)
                            .list())
                    .containsExactlyInAnyOrder(held, inMail);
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

            final int actual = repository.deleteByOwner(handle(owner), template);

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

            repository.deleteByItemIdExcept(template, List.of(handle(kept)));

            assertThat(count("SELECT count(*) FROM items WHERE item_template_id = ?", template))
                    .isOne();
            assertThat(count("SELECT count(*) FROM items WHERE id = ?", kept)).isOne();
        }

        @Test
        void deleteByItemIdExcept_shouldRemoveTheTemplate_whenNothingIsKept() {
            final int template = uniqueTemplate();
            insertItem(insertCharacter(), template, 1);

            repository.deleteByItemIdExcept(template, List.of());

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
        void findOwnersOfTemplate_shouldGiveOnlyTheAskedOwnersThatHaveTheTemplate() {
            final int template = uniqueTemplate();
            final UUID holder = insertCharacter();
            final UUID other = insertCharacter();
            final UUID notAsked = insertCharacter();
            insertItem(holder, template, 1);
            insertItem(holder, template, 1);
            insertItem(other, ADENA, 1);
            insertItem(notAsked, template, 1);

            assertThat(repository.findOwnersOfTemplate(template, Set.of(holder, other)))
                    .containsExactly(holder);
            assertThat(repository.findOwnersOfTemplate(template, Set.of())).isEmpty();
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
            """).param(registry.idOf(objectId)).query().singleRow();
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
