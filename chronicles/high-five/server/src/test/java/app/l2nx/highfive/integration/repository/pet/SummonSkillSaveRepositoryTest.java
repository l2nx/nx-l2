/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.pet;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.pet.SummonSkillSaveRepository;
import app.l2nx.highfive.repository.pet.model.CharacterSummonSkillSave;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class SummonSkillSaveRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final SummonSkillSaveRepository repository = DATA.repository(SummonSkillSaveRepository.class);

    private static CharacterSummonSkillSave save(UUID characterId, int classIndex, int skillId, int buffIndex) {
        return CharacterSummonSkillSave.builder()
                .id(CharacterSummonSkillSave.Key.builder()
                        .characterId(characterId)
                        .classIndex(classIndex)
                        .summonSkillId(1129)
                        .skillId(skillId)
                        .skillLevel(1)
                        .build())
                .remainingMs(null)
                .tickPhaseMs(0)
                .buffIndex(buffIndex)
                .build();
    }

    @Nested
    class FindAllByCharacterId {
        @Test
        void findAllByCharacterId_shouldReadTheEffectsInTheOrderTheyAreAppliedIn() {
            final UUID characterId = insertCharacter();
            final CharacterSummonSkillSave second = save(characterId, 0, 1068, 2);
            final CharacterSummonSkillSave first = save(characterId, 0, 1040, 1);
            final CharacterSummonSkillSave otherClass = save(characterId, 1, 1068, 1);
            DATA.template().insertAll(List.of(second, otherClass, first, save(insertCharacter(), 0, 1068, 1)));

            assertThat(repository.findAllByCharacterId(characterId)).containsExactly(first, second, otherClass);
        }
    }
}
