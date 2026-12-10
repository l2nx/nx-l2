/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.character.CharacterSubclassRepository;
import app.l2nx.highfive.repository.character.model.CharacterSubclass;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CharacterSubclassRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final CharacterSubclassRepository repository = DATA.repository(CharacterSubclassRepository.class);

    private static CharacterSubclass subclass(UUID characterId, int classIndex, int classId) {
        return CharacterSubclass.builder()
                .id(new CharacterSubclass.Key(characterId, classIndex))
                .classId(classId)
                .exp(835863)
                .sp(1000)
                .level(40)
                .build();
    }

    @Nested
    class FindAllByCharacterId {
        @Test
        void findAllByCharacterId_shouldReadEveryColumn_inClassIndexOrder() {
            final UUID characterId = insertCharacter();
            final CharacterSubclass second = subclass(characterId, 2, 3);
            final CharacterSubclass first = subclass(characterId, 1, 2);
            DATA.template().insertAll(List.of(second, first, subclass(insertCharacter(), 1, 2)));

            assertThat(repository.findAllByCharacterId(characterId)).containsExactly(first, second);
        }
    }
}
