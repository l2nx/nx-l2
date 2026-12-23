/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.shortcut.repository.CharacterMacro;
import app.l2nx.highfive.shortcut.repository.CharacterMacroRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CharacterMacroRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final CharacterMacroRepository repository = DATA.repository(CharacterMacroRepository.class);

    private static CharacterMacro macro(UUID characterId, int macroId) {
        return CharacterMacro.builder()
                .id(new CharacterMacro.Key(characterId, macroId))
                .icon(3)
                .name("Buff")
                .description("Self buffs")
                .acronym("BF")
                .commands("1,1204,0;3,0,0,/target;")
                .build();
    }

    @Nested
    class FindAllByCharacterId {
        @Test
        void findAllByCharacterId_shouldReadEveryColumnOfTheCharactersRows() {
            final UUID characterId = insertCharacter();
            final CharacterMacro full = macro(characterId, 1000);
            final CharacterMacro bare = CharacterMacro.builder()
                    .id(new CharacterMacro.Key(characterId, 1001))
                    .icon(1)
                    .build();
            DATA.template().insertAll(List.of(full, bare, macro(insertCharacter(), 1000)));

            assertThat(repository.findAllByCharacterId(characterId)).containsExactly(full, bare);
        }

        @Test
        void findAllByCharacterId_shouldKeepTheOrderTheyWereMadeIn() {
            final UUID characterId = insertCharacter();
            final List<CharacterMacro> made =
                    List.of(macro(characterId, 1000), macro(characterId, 1001), macro(characterId, 1002));
            DATA.template().insertAll(made.reversed());

            assertThat(repository.findAllByCharacterId(characterId)).containsExactlyElementsOf(made);
        }
    }
}
