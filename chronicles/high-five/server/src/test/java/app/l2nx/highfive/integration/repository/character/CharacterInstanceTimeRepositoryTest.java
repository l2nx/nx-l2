/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.character.CharacterInstanceTimeRepository;
import app.l2nx.highfive.repository.character.model.CharacterInstanceTime;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CharacterInstanceTimeRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final CharacterInstanceTimeRepository repository = DATA.repository(CharacterInstanceTimeRepository.class);

    private static CharacterInstanceTime time(UUID characterId, int instanceTemplateId, Instant reenterAt) {
        return CharacterInstanceTime.builder()
                .id(new CharacterInstanceTime.Key(characterId, instanceTemplateId))
                .reenterAt(reenterAt)
                .build();
    }

    @Nested
    class DeleteExpired {
        @Test
        void deleteExpired_shouldKeepOnlyTheTimesStillAhead() {
            final UUID characterId = insertCharacter();
            final CharacterInstanceTime ahead = time(characterId, 80, NOW.plusSeconds(60));
            DATA.template()
                    .insertAll(List.of(ahead, time(characterId, 81, NOW), time(characterId, 82, NOW.minusSeconds(1))));

            repository.deleteExpired(NOW);

            assertThat(repository.findAllByCharacterId(characterId)).containsExactly(ahead);
        }
    }
}
