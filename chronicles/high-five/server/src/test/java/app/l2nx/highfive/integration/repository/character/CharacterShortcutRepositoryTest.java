/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.entity.actor.enums.player.ShortcutType;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.character.CharacterShortcutRepository;
import app.l2nx.highfive.repository.character.model.CharacterShortcut;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CharacterShortcutRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final CharacterShortcutRepository repository = DATA.repository(CharacterShortcutRepository.class);

    private static CharacterShortcut action(UUID characterId, int classIndex) {
        return CharacterShortcut.builder()
                .id(CharacterShortcut.Key.builder()
                        .characterId(characterId)
                        .classIndex(classIndex)
                        .page(0)
                        .slot(1)
                        .build())
                .shortcutType(ShortcutType.ACTION)
                .targetId(2)
                .build();
    }

    @Nested
    class DeleteAllByCharacterName {
        @Test
        void deleteAllByCharacterName_shouldDeleteTheShortcutsOfEveryClassOfThatCharacterOnly() {
            final UUID characterId = insertCharacter();
            final CharacterShortcut other = action(insertCharacter(), 0);
            DATA.template().insertAll(List.of(action(characterId, 0), action(characterId, 1), other));
            final String name = JDBC.sql("SELECT name FROM characters WHERE id = ?")
                    .param(characterId)
                    .query(String.class)
                    .single();

            repository.deleteAllByCharacterName(name);

            assertThat(repository.findAllByCharacterId(characterId)).isEmpty();
            assertThat(repository.findAllByCharacterId(other.id().characterId()))
                    .containsExactly(other);
        }
    }
}
