/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.character.CharacterPremiumItemRepository;
import app.l2nx.highfive.repository.character.model.CharacterPremiumItem;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CharacterPremiumItemRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final CharacterPremiumItemRepository repository = DATA.repository(CharacterPremiumItemRepository.class);

    private static CharacterPremiumItem item(UUID characterId, int itemNum) {
        return CharacterPremiumItem.builder()
                .id(new CharacterPremiumItem.Key(characterId, itemNum))
                .itemTemplateId(57)
                .count(10)
                .senderName("Shop")
                .build();
    }

    @Nested
    class FindAllByCharacterId {
        @Test
        void findAllByCharacterId_shouldReadTheItemsOfTheCharacter_inNumberOrder() {
            final UUID characterId = insertCharacter();
            DATA.template().insertAll(List.of(item(characterId, 2), item(characterId, 1), item(insertCharacter(), 1)));

            assertThat(repository.findAllByCharacterId(characterId))
                    .containsExactly(item(characterId, 1), item(characterId, 2));
        }
    }
}
