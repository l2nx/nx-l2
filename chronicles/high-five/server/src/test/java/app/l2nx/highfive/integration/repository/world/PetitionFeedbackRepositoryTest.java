/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.world;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.world.PetitionFeedbackRepository;
import app.l2nx.highfive.repository.world.model.PetitionFeedbackRow;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class PetitionFeedbackRepositoryTest extends RepositoryTest {
    private final PetitionFeedbackRepository repository = new PetitionFeedbackRepository(JDBC);

    private static List<Object> stored(UUID characterId) {
        return JDBC.sql("SELECT gm_character_id, rating, message FROM petition_feedbacks WHERE character_id = ?")
                .param(characterId)
                .query((rs, rowNum) -> Arrays.<Object>asList(
                        rs.getObject("gm_character_id", UUID.class), rs.getInt("rating"), rs.getString("message")))
                .single();
    }

    private static PetitionFeedbackRow feedback(UUID characterId, UUID gmCharacterId, int rating, String message) {
        return PetitionFeedbackRow.builder()
                .id(EntityIds.next())
                .characterId(characterId)
                .gmCharacterId(gmCharacterId)
                .rating(rating)
                .message(message)
                .createdAt(NOW)
                .build();
    }

    @Nested
    class Insert {
        @Test
        void insert_shouldStoreCharacterAndGmUuids_whenRated() {
            final UUID character = insertCharacter();
            final UUID gm = insertCharacter();

            repository.insert(feedback(character, gm, 4, "Thanks"));

            assertThat(stored(character)).containsExactly(gm, 4, "Thanks");
        }

        @Test
        void insert_shouldStoreNullMessage_whenMessageIsBlank() {
            final UUID character = insertCharacter();
            final UUID gm = insertCharacter();

            repository.insert(feedback(character, gm, 0, ""));

            assertThat(stored(character)).containsExactly(gm, 0, null);
        }

        @Test
        void insert_shouldStoreTheFeedbackOnce_whenInsertedAgainUnderItsId() {
            final UUID character = insertCharacter();
            final PetitionFeedbackRow feedback = feedback(character, insertCharacter(), 3, null);

            repository.insert(feedback);
            repository.insert(feedback);

            assertThat(JDBC.sql("SELECT id FROM petition_feedbacks WHERE character_id = ?")
                            .param(character)
                            .query(UUID.class)
                            .list())
                    .containsExactly(feedback.id());
        }
    }
}
