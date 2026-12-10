/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.social;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.social.CharacterContactRepository;
import app.l2nx.highfive.repository.social.model.CharacterContact;
import app.l2nx.highfive.repository.social.model.CharacterContactName;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CharacterContactRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final CharacterContactRepository repository = DATA.repository(CharacterContactRepository.class);

    @Nested
    class FindContactNames {
        @Test
        void findContactNames_shouldReadEachContactWithItsName() {
            final UUID characterId = insertCharacter();
            final UUID contactId = insertCharacter();
            DATA.template()
                    .insert(new CharacterContact(CharacterContact.Key.builder()
                            .characterId(characterId)
                            .contactCharacterId(contactId)
                            .build()));
            DATA.template()
                    .insert(new CharacterContact(CharacterContact.Key.builder()
                            .characterId(contactId)
                            .contactCharacterId(characterId)
                            .build()));
            final String name = JDBC.sql("SELECT name FROM characters WHERE id = ?")
                    .param(contactId)
                    .query(String.class)
                    .single();

            assertThat(repository.findContactNames(characterId))
                    .containsExactly(new CharacterContactName(contactId, name));
        }
    }
}
