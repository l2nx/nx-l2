/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.character.CharacterRecipeShopRepository;
import app.l2nx.highfive.repository.character.model.CharacterRecipeShopItem;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CharacterRecipeShopRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final CharacterRecipeShopRepository repository = DATA.repository(CharacterRecipeShopRepository.class);

    private static CharacterRecipeShopItem item(UUID characterId, int recipeId, int sortOrder) {
        return CharacterRecipeShopItem.builder()
                .id(new CharacterRecipeShopItem.Key(characterId, recipeId))
                .price(1_000)
                .sortOrder(sortOrder)
                .build();
    }

    @Nested
    class FindAllByCharacterId {
        @Test
        void findAllByCharacterId_shouldReadTheShop_inItsOrder() {
            final UUID characterId = insertCharacter();
            final CharacterRecipeShopItem second = item(characterId, 10, 2);
            final CharacterRecipeShopItem first = item(characterId, 11, 1);
            DATA.template().insertAll(List.of(second, first, item(insertCharacter(), 10, 1)));

            assertThat(repository.findAllByCharacterId(characterId)).containsExactly(first, second);
        }
    }
}
