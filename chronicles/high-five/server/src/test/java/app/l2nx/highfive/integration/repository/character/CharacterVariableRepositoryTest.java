/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.character.CharacterVariableRepository;
import app.l2nx.highfive.repository.character.model.CharacterVariable;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CharacterVariableRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final CharacterVariableRepository repository = DATA.repository(CharacterVariableRepository.class);

    private static CharacterVariable variable(UUID characterId, String name, String content) {
        return CharacterVariable.builder()
                .id(new CharacterVariable.Key(characterId, name))
                .content(content)
                .build();
    }

    @Nested
    class FindAllByCharacterId {
        @Test
        void findAllByCharacterId_shouldReadTheVariablesOfTheCharacter_inNameOrder() {
            final UUID characterId = insertCharacter();
            DATA.template().insert(variable(characterId, "B", null));
            DATA.template().insert(variable(characterId, "A", "1"));
            DATA.template().insert(variable(insertCharacter(), "A", "2"));

            assertThat(repository.findAllByCharacterId(characterId))
                    .containsExactly(variable(characterId, "A", "1"), variable(characterId, "B", null));
        }
    }

    @Nested
    class Upsert {
        @Test
        void upsert_shouldReplaceTheValue_whenTheVariableIsStored() {
            final UUID characterId = insertCharacter();
            repository.upsert(characterId, "PASSES", "1");

            repository.upsert(characterId, "PASSES", "2");

            assertThat(repository.findAllByCharacterId(characterId))
                    .containsExactly(variable(characterId, "PASSES", "2"));
        }
    }
}
