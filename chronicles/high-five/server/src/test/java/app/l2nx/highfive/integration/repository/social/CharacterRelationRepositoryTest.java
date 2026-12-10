/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.social;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.social.CharacterRelationRepository;
import app.l2nx.highfive.repository.social.model.CharacterRelation;
import app.l2nx.highfive.repository.social.model.RelationType;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CharacterRelationRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final CharacterRelationRepository repository = DATA.repository(CharacterRelationRepository.class);

    private static CharacterRelation relation(UUID characterId, UUID targetId, RelationType type) {
        return new CharacterRelation(CharacterRelation.Key.builder()
                .characterId(characterId)
                .targetCharacterId(targetId)
                .relation(type)
                .build());
    }

    @Nested
    class FindTargets {
        @Test
        void findTargets_shouldReadTheTargetsOfTheRelation() {
            final UUID characterId = insertCharacter();
            final UUID friendId = insertCharacter();
            final UUID blockedId = insertCharacter();
            DATA.template()
                    .insertAll(List.of(
                            relation(characterId, friendId, RelationType.FRIEND),
                            relation(characterId, blockedId, RelationType.BLOCK),
                            relation(friendId, characterId, RelationType.FRIEND)));

            assertThat(repository.findTargets(characterId, RelationType.FRIEND)).containsExactly(friendId);
            assertThat(repository.findTargets(characterId, RelationType.BLOCK)).containsExactly(blockedId);
            assertThat(repository.findAllByCharacterId(characterId))
                    .containsExactlyInAnyOrder(
                            relation(characterId, friendId, RelationType.FRIEND),
                            relation(characterId, blockedId, RelationType.BLOCK));
        }
    }
}
