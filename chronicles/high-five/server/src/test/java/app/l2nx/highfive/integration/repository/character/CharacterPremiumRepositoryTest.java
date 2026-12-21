/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.identity.EntityIds;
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
            repository.upsert(characterId, EntityIds.next(), NOW);

            repository.upsert(characterId, EntityIds.next(), NOW.plusSeconds(60));

            assertThat(repository.findById(characterId))
                    .contains(new CharacterPremium(characterId, NOW.plusSeconds(60)));
        }

        @Test
        void upsert_shouldKeepTheEnd_whenTheGrantIsWrittenAgain() {
            final UUID characterId = insertCharacter();
            final UUID grantId = EntityIds.next();
            repository.upsert(characterId, grantId, NOW);

            repository.upsert(characterId, grantId, NOW.plusSeconds(60));

            assertThat(repository.findById(characterId)).contains(new CharacterPremium(characterId, NOW));
        }
    }
}
