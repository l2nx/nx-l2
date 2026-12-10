/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.character.CharacterSkillSaveRepository;
import app.l2nx.highfive.repository.character.model.CharacterSkillSave;
import app.l2nx.highfive.repository.character.model.OnlineStatus;
import app.l2nx.highfive.repository.character.model.SkillRestoreType;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;

@ResourceLock("character_skill_saves")
@ResourceLock("characters.online_status")
class CharacterSkillSaveRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final CharacterSkillSaveRepository repository = DATA.repository(CharacterSkillSaveRepository.class);

    private static CharacterSkillSave effect(UUID characterId, int buffOrder) {
        return CharacterSkillSave.builder()
                .id(CharacterSkillSave.Key.builder()
                        .characterId(characterId)
                        .classIndex(0)
                        .skillId(1204)
                        .skillLevel(2)
                        .build())
                .restoreType(SkillRestoreType.EFFECT)
                .endsAtGameMs(9_000_060_000L)
                .tickOriginGameMs(8_999_999_500L)
                .reuseDelayMs(4000)
                .reuseEndsAt(NOW.plusSeconds(4))
                .buffOrder(buffOrder)
                .build();
    }

    private static CharacterSkillSave reuse(UUID characterId, int skillId, int buffOrder) {
        return CharacterSkillSave.builder()
                .id(CharacterSkillSave.Key.builder()
                        .characterId(characterId)
                        .classIndex(0)
                        .skillId(skillId)
                        .skillLevel(3)
                        .build())
                .restoreType(SkillRestoreType.REUSE)
                .reuseDelayMs(300_000)
                .reuseEndsAt(NOW.plusSeconds(200))
                .buffOrder(buffOrder)
                .build();
    }

    private static List<CharacterSkillSave> saved(UUID characterId) {
        final List<CharacterSkillSave> saves = List.of(effect(characterId, 1), reuse(characterId, 121, 2));
        DATA.template().insertAll(saves);
        return saves;
    }

    @Nested
    class FindAllByCharacterId {
        @Test
        void findAllByCharacterId_shouldReadEveryColumn_inTheOrderOfEachClass() {
            final UUID characterId = insertCharacter();
            final CharacterSkillSave second = reuse(characterId, 121, 2);
            final CharacterSkillSave first = effect(characterId, 1);
            final CharacterSkillSave otherClass = CharacterSkillSave.builder()
                    .id(CharacterSkillSave.Key.builder()
                            .characterId(characterId)
                            .classIndex(1)
                            .skillId(1068)
                            .skillLevel(1)
                            .build())
                    .restoreType(SkillRestoreType.EFFECT)
                    .tickOriginGameMs(8_000_000_000L)
                    .frozenAtGameMs(8_000_000_000L)
                    .buffOrder(1)
                    .build();
            DATA.template().insertAll(List.of(otherClass, second, first, effect(insertCharacter(), 1)));

            assertThat(repository.findAllByCharacterId(characterId)).containsExactly(first, second, otherClass);
        }
    }

    @Nested
    class DeleteSkillOfOfflineCharacters {
        @Test
        void deleteSkillOfOfflineCharacters_shouldKeepSavesOfOnlineCharacters() {
            final UUID offline = insertCharacter();
            final UUID online = insertCharacter();
            JDBC.sql("UPDATE characters SET online_status = ? WHERE id = ?")
                    .param(OnlineStatus.ONLINE.name())
                    .param(online)
                    .update();
            saved(offline);
            final List<CharacterSkillSave> onlineSaves = saved(online);

            repository.deleteSkillOfOfflineCharacters(121, Set.of());

            assertThat(repository.findAllByCharacterId(offline)).containsExactly(effect(offline, 1));
            assertThat(repository.findAllByCharacterId(online)).isEqualTo(onlineSaves);
        }

        @Test
        void deleteSkillOfOfflineCharacters_shouldSpareTheExceptedCharacters() {
            final UUID spared = insertCharacter();
            final UUID offline = insertCharacter();
            final List<CharacterSkillSave> sparedSaves = saved(spared);
            saved(offline);

            repository.deleteSkillOfOfflineCharacters(121, Set.of(spared));

            assertThat(repository.findAllByCharacterId(spared)).isEqualTo(sparedSaves);
            assertThat(repository.findAllByCharacterId(offline)).containsExactly(effect(offline, 1));
        }
    }

    @Nested
    class DeleteSkill {
        @Test
        void deleteSkill_shouldDeleteTheSkillOfOneCharacter() {
            final UUID character = insertCharacter();
            final UUID other = insertCharacter();
            saved(character);
            final List<CharacterSkillSave> otherSaves = saved(other);

            repository.deleteSkill(character, 121);

            assertThat(repository.findAllByCharacterId(character)).containsExactly(effect(character, 1));
            assertThat(repository.findAllByCharacterId(other)).isEqualTo(otherSaves);
        }
    }

    @Nested
    class DeleteExpiredReuse {
        @Test
        void deleteExpiredReuse_shouldRemoveOnlyEndedReuseRows() {
            final UUID characterId = insertCharacter();
            final CharacterSkillSave ended = reuse(characterId, 122, 1).toBuilder()
                    .reuseEndsAt(NOW.minusSeconds(1))
                    .build();
            final CharacterSkillSave running = reuse(characterId, 121, 2);
            final CharacterSkillSave endedEffect = effect(characterId, 3).toBuilder()
                    .reuseEndsAt(NOW.minusSeconds(1))
                    .build();
            DATA.template().insertAll(List.of(ended, running, endedEffect));

            repository.deleteExpiredReuse(NOW);

            assertThat(repository.findAllByCharacterId(characterId)).containsExactly(running, endedEffect);
        }
    }
}
