/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.character.CharacterRecommendationRepository;
import app.l2nx.highfive.repository.character.model.CharacterRecommendation;
import java.time.LocalDate;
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
    private static final LocalDate DAY = LocalDate.of(2027, 1, 15);

    private final CharacterRecommendationRepository repository =
            DATA.repository(CharacterRecommendationRepository.class);

    @Nested
    class ResetDaily {
        @ParameterizedTest(name = "received {0} -> {1}")
        @CsvSource({"5, 0", "20, 0", "25, 5"})
        void resetDaily_shouldLowerReceivedNotBelowZero(int received, int expected) {
            final UUID characterId = stored(received);

            repository.resetDaily(DAY, 20, 3600000, 20);

            assertThat(repository.findById(characterId)).contains(resetOn(DAY, characterId, expected));
        }

        @Test
        void resetDaily_shouldSpareTheExceptedCharacters() {
            final UUID spared = stored(25);
            final UUID reset = stored(25);

            repository.resetDaily(DAY, 20, 3600000, 20, Set.of(spared));

            assertThat(repository.findById(spared)).contains(recommendation(spared, 25, 0, 0));
            assertThat(repository.findById(reset)).contains(resetOn(DAY, reset, 5));
        }

        @Test
        void resetDaily_shouldResetOneCharacter() {
            final UUID reset = stored(25);
            final UUID other = stored(25);

            repository.resetDaily(reset, DAY, 20, 3600000, 20);

            assertThat(repository.findById(reset)).contains(resetOn(DAY, reset, 5));
            assertThat(repository.findById(other)).contains(recommendation(other, 25, 0, 0));
        }

        @Test
        void resetDaily_shouldLowerReceivedOncePerDay_whenTheResetOfTheDayIsWrittenAgain() {
            final UUID characterId = stored(45);

            repository.resetDaily(DAY, 20, 3600000, 20);
            repository.resetDaily(DAY, 20, 3600000, 20, Set.of(EntityIds.next()));
            final int afterTheDay = received(characterId);
            repository.resetDaily(DAY.plusDays(1), 20, 3600000, 20);

            assertThat(afterTheDay).isEqualTo(25);
            assertThat(received(characterId)).as("after the next day").isEqualTo(5);
        }

        @Test
        void resetDaily_shouldLowerReceivedOfOneCharacterOncePerDay_whenTheResetOfTheDayIsWrittenAgain() {
            final UUID characterId = stored(45);

            repository.resetDaily(characterId, DAY, 20, 3600000, 20);
            repository.resetDaily(characterId, DAY, 20, 3600000, 20);
            final int afterTheDay = received(characterId);
            repository.resetDaily(DAY, 20, 3600000, 20);

            assertThat(afterTheDay).isEqualTo(25);
            assertThat(received(characterId))
                    .as("the bulk reset of the same day")
                    .isEqualTo(25);
        }
    }

    private int received(UUID characterId) {
        return repository.findById(characterId).orElseThrow().received();
    }

    private static CharacterRecommendation resetOn(LocalDate day, UUID characterId, int received) {
        return recommendation(characterId, received, 20, 3600000).toBuilder()
                .dailyResetOn(day)
                .build();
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
