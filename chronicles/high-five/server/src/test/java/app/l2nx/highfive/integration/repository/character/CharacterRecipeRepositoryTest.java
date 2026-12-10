/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.character.CharacterRecipeRepository;
import app.l2nx.highfive.repository.character.model.CharacterRecipe;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CharacterRecipeRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final CharacterRecipeRepository repository = DATA.repository(CharacterRecipeRepository.class);

    private static CharacterRecipe recipe(UUID characterId, int classIndex, int recipeId, boolean dwarven) {
        return CharacterRecipe.builder()
                .id(CharacterRecipe.Key.builder()
                        .characterId(characterId)
                        .classIndex(classIndex)
                        .recipeId(recipeId)
                        .build())
                .dwarven(dwarven)
                .build();
    }

    @Nested
    class FindAllByCharacterId {
        @Test
        void findAllByCharacterId_shouldReadTheCommonAndDwarvenRecipes() {
            final UUID characterId = insertCharacter();
            final CharacterRecipe common = recipe(characterId, 0, 10, false);
            final CharacterRecipe dwarven = recipe(characterId, 1, 11, true);
            DATA.template().insertAll(List.of(common, dwarven, recipe(insertCharacter(), 0, 10, false)));

            assertThat(repository.findAllByCharacterId(characterId)).containsExactlyInAnyOrder(common, dwarven);
        }
    }
}
