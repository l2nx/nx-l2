/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.character.CharacterRecommendationRepository;
import app.l2nx.highfive.repository.character.model.CharacterRecommendation;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ResourceLock("character_recommendations")
class CharacterRecommendationRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final CharacterRecommendationRepository repository =
            DATA.repository(CharacterRecommendationRepository.class);

    @Nested
    class ResetDaily {
        @ParameterizedTest(name = "received {0} -> {1}")
        @CsvSource({"5, 0", "20, 0", "25, 5"})
        void resetDaily_shouldLowerReceivedNotBelowZero(int received, int expected) {
            final UUID characterId = stored(received);

            repository.resetDaily(20, 3600000, 20);

            assertThat(repository.findById(characterId)).contains(recommendation(characterId, expected, 20, 3600000));
        }

        @Test
        void resetDaily_shouldSpareTheExceptedCharacters() {
            final UUID spared = stored(25);
            final UUID reset = stored(25);

            repository.resetDaily(20, 3600000, 20, Set.of(spared));

            assertThat(repository.findById(spared)).contains(recommendation(spared, 25, 0, 0));
            assertThat(repository.findById(reset)).contains(recommendation(reset, 5, 20, 3600000));
        }

        @Test
        void resetDaily_shouldResetOneCharacter() {
            final UUID reset = stored(25);
            final UUID other = stored(25);

            repository.resetDaily(reset, 20, 3600000, 20);

            assertThat(repository.findById(reset)).contains(recommendation(reset, 5, 20, 3600000));
            assertThat(repository.findById(other)).contains(recommendation(other, 25, 0, 0));
        }
    }

    private static UUID stored(int received) {
        final UUID characterId = insertCharacter();
        DATA.template().insert(recommendation(characterId, received, 0, 0));
        return characterId;
    }

    private static CharacterRecommendation recommendation(
            UUID characterId, int received, int leftToGive, long bonusTimeLeftMs) {
        return CharacterRecommendation.builder()
                .characterId(characterId)
                .received(received)
                .leftToGive(leftToGive)
                .bonusTimeLeftMs(bonusTimeLeftMs)
                .build();
    }
}
