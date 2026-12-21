/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.character.StoredCharacter;
import app.l2nx.highfive.character.repository.StoredCharacterRepository;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.item.model.ItemAugmentation;
import app.l2nx.highfive.repository.item.model.ItemElemental;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.item.model.ItemVariable;
import app.l2nx.highfive.repository.pet.model.PetEntity;
import app.l2nx.highfive.repository.pet.model.PetSkillSave;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;

class StoredCharacterRepositoryTest extends RepositoryTest {
    private final StoredCharacterRepository repository = StoredCharacterRepositories.of(JDBC, JDBC_TEMPLATE, registry);

    @Nested
    class Find {
        @Test
        void find_shouldBeEmpty_whenTheCharacterHasNoRow() {
            assertThat(repository.find(UUID.randomUUID())).isEmpty();
        }

        @Test
        void find_shouldReadTheItemsOfEveryContainerWithTheirAttributes_andAllocateNoItemHandle() {
            final UUID character = insertCharacter();
            final UUID sword = insertItem(character, 6_579, 1);
            JDBC.sql("UPDATE items SET location = 'PAPERDOLL', location_slot = 7 WHERE id = ?")
                    .param(sword)
                    .update();
            final UUID stored = insertItem(character, 57, 10);
            JDBC.sql("UPDATE items SET location = 'WAREHOUSE', location_slot = NULL WHERE id = ?")
                    .param(stored)
                    .update();
            final UUID sent = insertItem(character, 1_060, 3);
            JDBC.sql("UPDATE items SET location = 'FREIGHT', location_slot = NULL WHERE id = ?")
                    .param(sent)
                    .update();
            JDBC.sql("INSERT INTO item_augmentations (item_id, augmentation_id) VALUES (?, 101)")
                    .param(sword)
                    .update();
            JDBC.sql("INSERT INTO item_elementals (item_id, element, element_value) VALUES (?, 0, 120)")
                    .param(sword)
                    .update();
            JDBC.sql("INSERT INTO item_variables (item_id, name, content) VALUES (?, 'transmogId', '6580')")
                    .param(sword)
                    .update();
            registry.handleOf(character);
            final int allocatedBefore = registry.allocatedCount();

            final StoredCharacter actual = repository.find(character).orElseThrow();

            assertThat(actual.inventory()).singleElement().satisfies(item -> {
                assertThat(item.id()).isEqualTo(sword);
                assertThat(item.location()).isEqualTo(ItemLocation.PAPERDOLL);
                assertThat(item.locationSlot()).isEqualTo(7);
                assertThat(item.augmentation()).isEqualTo(new ItemAugmentation(101));
                assertThat(item.elementals())
                        .containsExactly(ItemElemental.builder()
                                .element((byte) 0)
                                .value(120)
                                .build());
                assertThat(item.variables())
                        .containsExactly(ItemVariable.builder()
                                .name("transmogId")
                                .content("6580")
                                .build());
            });
            assertThat(actual.warehouse()).extracting(ItemEntity::id).containsExactly(stored);
            assertThat(actual.freight()).extracting(ItemEntity::id).containsExactly(sent);
            assertThat(registry.allocatedCount()).as("handles come on the loop").isEqualTo(allocatedBefore);
        }

        @Test
        void find_shouldReadThePetItemsOfTheMaster_andThePetOfAControlItemWithItsSkillSaves() {
            final UUID character = insertCharacter();
            final UUID collar = insertItem(character, 2_375, 1);
            final UUID food = insertItem(character, 2_515, 20);
            JDBC.sql("UPDATE items SET location = 'PET', location_slot = NULL WHERE id = ?")
                    .param(food)
                    .update();
            final UUID armor = insertItem(character, 6_579, 1);
            JDBC.sql("UPDATE items SET location = 'PET_EQUIP', location_slot = 6 WHERE id = ?")
                    .param(armor)
                    .update();
            JDBC.sql("""
                INSERT INTO pets (
                    item_id, name, pet_level, current_hp, current_mp, exp, sp, fed, restore_on_login,
                    effects_saved_at_game_ms)
                VALUES (?, 'Rex', 55, 900, 300, 1000, 20, 80, true, 9000000000)                """).param(collar).update();
            JDBC.sql("""
                INSERT INTO character_pet_skill_saves (item_id, skill_id, skill_level, ends_at_game_ms,
                                                       tick_origin_game_ms, buff_index)
                VALUES (?, 1204, 2, NULL, 8999999600, 1), (?, 1068, 3, 9000052700, 9000000000, 0)                """).params(collar, collar).update();

            final StoredCharacter actual = repository.find(character).orElseThrow();

            assertThat(actual.petItems()).extracting(ItemEntity::id).containsExactlyInAnyOrder(food, armor);
            assertThat(actual.inventory())
                    .singleElement()
                    .satisfies(item -> assertThat(item.pet())
                            .isEqualTo(PetEntity.builder()
                                    .name("Rex")
                                    .level(55)
                                    .currentHp(900)
                                    .currentMp(300)
                                    .exp(1000)
                                    .sp(20)
                                    .fed(80)
                                    .restore(true)
                                    .effectsSavedAtGameMs(9_000_000_000L)
                                    .skillSaves(List.of(
                                            PetSkillSave.builder()
                                                    .skillId(1068)
                                                    .skillLevel(3)
                                                    .endsAtGameMs(9_000_052_700L)
                                                    .tickOriginGameMs(9_000_000_000L)
                                                    .build(),
                                            PetSkillSave.builder()
                                                    .skillId(1204)
                                                    .skillLevel(2)
                                                    .tickOriginGameMs(8_999_999_600L)
                                                    .build()))
                                    .build()));
        }

        @Test
        void find_shouldGiveTheSubclassIndex_whenTheActiveClassIsASubclass() {
            final UUID character = insertCharacter();
            JDBC.sql("UPDATE characters SET class_id = 12 WHERE id = ?")
                    .param(character)
                    .update();
            JDBC.sql("""
                INSERT INTO character_subclasses (character_id, class_index, class_id, exp, sp, class_level)
                VALUES (?, 1, 12, 0, 0, 40)\
                """).param(character).update();
            JDBC.sql("""
                INSERT INTO character_skills (character_id, class_index, skill_id, skill_level)
                VALUES (?, 0, 3, 1), (?, 1, 1177, 5)\
                """).params(character, character).update();

            final StoredCharacter actual = repository.find(character).orElseThrow();

            assertThat(actual.classIndex()).isEqualTo(1);
        }

        @Test
        void find_shouldReadTheBbsFavoritesOfTheCharacter() {
            final UUID character = insertCharacter();
            final UUID other = insertCharacter();
            JDBC.sql("""
                INSERT INTO bbs_favorites (character_id, title, bypass, added_at)
                VALUES (?, 'Home', '_bbshome', now()), (?, 'Clan', '_bbsclan', now())\
                """).params(character, other).update();

            final StoredCharacter actual = repository.find(character).orElseThrow();

            assertThat(actual.bbsFavorites())
                    .singleElement()
                    .satisfies(favorite -> assertThat(favorite.characterId()).isEqualTo(character))
                    .satisfies(favorite -> assertThat(favorite.bypass()).isEqualTo("_bbshome"));
        }

        @Test
        void find_shouldGiveTheBaseClassIndex_whenTheActiveSubclassRowIsMissing() {
            final UUID character = insertCharacter();
            JDBC.sql("UPDATE characters SET class_id = 12 WHERE id = ?")
                    .param(character)
                    .update();
            JDBC.sql("""
                INSERT INTO character_skills (character_id, class_index, skill_id, skill_level)
                VALUES (?, 0, 3, 1), (?, 1, 1177, 5)\
                """).params(character, character).update();

            final StoredCharacter actual = repository.find(character).orElseThrow();

            assertThat(actual.classIndex()).isZero();
        }

        @Test
        @ResourceLock("character_recommendations")
        void find_shouldReadReferencesAsIds_andTheWorldEntryRows() {
            final UUID character = insertCharacter();
            final UUID friend = insertCharacter();
            final UUID blocked = insertCharacter();
            JDBC.sql("UPDATE characters SET name = 'Contact' WHERE id = ?")
                    .param(friend)
                    .update();
            JDBC.sql("""
                INSERT INTO character_relations (character_id, target_character_id, relation)
                VALUES (?, ?, 'FRIEND'), (?, ?, 'BLOCK')\
                """).params(character, friend, character, blocked).update();
            JDBC.sql("INSERT INTO character_contacts (character_id, contact_character_id) VALUES (?, ?)")
                    .params(character, friend)
                    .update();
            JDBC.sql("INSERT INTO character_variables (character_id, name, content) VALUES (?, 'EXPOFF', 'true')")
                    .param(character)
                    .update();
            JDBC.sql("""
                INSERT INTO character_quests (character_id, quest_name, name, content)
                VALUES (?, 'Q00001_LettersOfLove', '<state>', 'Started'), (?, 'Q00001_LettersOfLove', 'cond', '2')\
                """).params(character, character).update();
            JDBC.sql("""
                INSERT INTO character_recommendations (character_id, received, left_to_give, bonus_time_left_ms)
                VALUES (?, 4, 9, 3600000)\
                """).param(character).update();
            registry.handleOf(character);
            final int allocatedBefore = registry.allocatedCount();

            final StoredCharacter actual = repository.find(character).orElseThrow();

            assertThat(actual.friends()).containsExactly(friend);
            assertThat(actual.blocked()).containsExactly(blocked);
            assertThat(actual.contacts()).containsExactly(Map.entry(friend, "Contact"));
            assertThat(actual.variables()).containsExactly(Map.entry("EXPOFF", "true"));
            assertThat(actual.worldEntry().questStates()).hasSize(1);
            assertThat(actual.worldEntry().questVariables()).hasSize(1);
            assertThat(actual.worldEntry().recommendation().received()).isEqualTo(4);
            assertThat(actual.worldEntry().premiumEndsAt()).isNull();
            assertThat(actual.worldEntry().transmogItemIds()).isEqualTo(List.of());
            assertThat(registry.allocatedCount())
                    .as("referenced characters get no handle")
                    .isEqualTo(allocatedBefore);
        }
    }
}
