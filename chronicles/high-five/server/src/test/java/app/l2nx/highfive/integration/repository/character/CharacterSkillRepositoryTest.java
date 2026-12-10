/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.character.CharacterSkillRepository;
import app.l2nx.highfive.repository.character.model.CharacterSkill;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CharacterSkillRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final CharacterSkillRepository repository = DATA.repository(CharacterSkillRepository.class);

    private static CharacterSkill skill(UUID characterId, int classIndex, int skillId) {
        return CharacterSkill.builder()
                .id(CharacterSkill.Key.builder()
                        .characterId(characterId)
                        .classIndex(classIndex)
                        .skillId(skillId)
                        .build())
                .skillLevel(3)
                .build();
    }

    @Nested
    class FindAllByCharacterId {
        @Test
        void findAllByCharacterId_shouldReadTheSkillsOfEveryClass() {
            final UUID characterId = insertCharacter();
            final CharacterSkill base = skill(characterId, 0, 3);
            final CharacterSkill subclass = skill(characterId, 1, 3);
            DATA.template().insertAll(List.of(base, subclass, skill(insertCharacter(), 0, 3)));

            assertThat(repository.findAllByCharacterId(characterId)).containsExactlyInAnyOrder(base, subclass);
        }
    }
}
