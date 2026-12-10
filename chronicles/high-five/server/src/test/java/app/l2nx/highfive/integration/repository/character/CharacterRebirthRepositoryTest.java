/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.character.CharacterRebirthRepository;
import app.l2nx.highfive.repository.character.model.CharacterRebirth;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CharacterRebirthRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final CharacterRebirthRepository repository = DATA.repository(CharacterRebirthRepository.class);

    @Nested
    class FindById {
        @Test
        void findById_shouldReadTheSelectedSkillsAsAList() {
            final UUID characterId = insertCharacter();
            final CharacterRebirth rebirth = CharacterRebirth.builder()
                    .characterId(characterId)
                    .rebirthCount(2)
                    .selectedSkillIds(List.of(3, 4))
                    .build();
            DATA.template().insert(rebirth);

            assertThat(repository.findById(characterId)).contains(rebirth);
        }
    }
}
