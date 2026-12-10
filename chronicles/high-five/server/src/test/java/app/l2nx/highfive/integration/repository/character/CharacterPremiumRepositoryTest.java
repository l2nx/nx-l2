/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.character.CharacterPremiumRepository;
import app.l2nx.highfive.repository.character.model.CharacterPremium;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CharacterPremiumRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final CharacterPremiumRepository repository = DATA.repository(CharacterPremiumRepository.class);

    @Nested
    class Upsert {
        @Test
        void upsert_shouldReplaceTheEnd_whenAPremiumIsStored() {
            final UUID characterId = insertCharacter();
            repository.upsert(characterId, NOW);

            repository.upsert(characterId, NOW.plusSeconds(60));

            assertThat(repository.findById(characterId))
                    .contains(new CharacterPremium(characterId, NOW.plusSeconds(60)));
        }
    }
}
