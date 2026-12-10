/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.character.CharacterTransmogRepository;
import app.l2nx.highfive.repository.character.model.CharacterTransmog;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CharacterTransmogRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final CharacterTransmogRepository repository = DATA.repository(CharacterTransmogRepository.class);

    private static CharacterTransmog transmog(UUID characterId, int itemTemplateId) {
        return new CharacterTransmog(new CharacterTransmog.Key(characterId, itemTemplateId));
    }

    @Nested
    class FindAllByCharacterId {
        @Test
        void findAllByCharacterId_shouldReadTheUnlocksOfTheCharacter_withoutThoseOfTheAccount() {
            final UUID characterId = insertCharacter();
            final UUID accountId = JDBC.sql("SELECT account_id FROM characters WHERE id = ?")
                    .param(characterId)
                    .query(UUID.class)
                    .single();
            DATA.template().insertAll(List.of(transmog(characterId, 6379), transmog(characterId, 6378)));
            repository.addForAccount(accountId, List.of(6380));

            assertThat(repository.findAllByCharacterId(characterId))
                    .containsExactly(transmog(characterId, 6378), transmog(characterId, 6379));
        }
    }

    @Nested
    class AddForAccount {
        @Test
        void addForAccount_shouldKeepTheStoredUnlocks() {
            final UUID accountId = EntityIds.next();
            repository.addForAccount(accountId, List.of(6379, 6378));

            repository.addForAccount(accountId, List.of(6378, 6380));

            assertThat(repository.findByAccount(accountId)).containsExactly(6378, 6379, 6380);
        }
    }
}
