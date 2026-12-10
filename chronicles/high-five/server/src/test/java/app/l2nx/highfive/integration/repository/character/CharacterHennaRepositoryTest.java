/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.character.CharacterHennaRepository;
import app.l2nx.highfive.repository.character.model.CharacterHenna;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CharacterHennaRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final CharacterHennaRepository repository = DATA.repository(CharacterHennaRepository.class);

    private static CharacterHenna henna(UUID characterId, int classIndex, int slot) {
        return CharacterHenna.builder()
                .id(CharacterHenna.Key.builder()
                        .characterId(characterId)
                        .classIndex(classIndex)
                        .slot(slot)
                        .build())
                .hennaId(20)
                .build();
    }

    @Nested
    class FindAllByCharacterId {
        @Test
        void findAllByCharacterId_shouldReadTheHennasOfEveryClass_inSlotOrder() {
            final UUID characterId = insertCharacter();
            final CharacterHenna third = henna(characterId, 0, 3);
            final CharacterHenna first = henna(characterId, 1, 1);
            DATA.template().insertAll(List.of(third, first, henna(insertCharacter(), 0, 1)));

            assertThat(repository.findAllByCharacterId(characterId)).containsExactly(first, third);
        }
    }
}
