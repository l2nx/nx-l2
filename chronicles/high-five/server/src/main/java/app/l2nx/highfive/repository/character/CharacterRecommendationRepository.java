/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character;

import app.l2nx.highfive.repository.character.model.CharacterRecommendation;
import java.util.Collection;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterRecommendationRepository extends ListCrudRepository<CharacterRecommendation, UUID> {
    /**
     * The daily reset of every stored character: new recommendations to give, a new bonus time, and the received
     * count lowered by {@code receivedDecrease}, not below 0.
     */
    @Modifying
    @Query("""
        UPDATE character_recommendations
        SET left_to_give = :leftToGive, bonus_time_left_ms = :bonusTimeLeftMs,
            received = GREATEST(received - :receivedDecrease, 0)\
        """)
    void resetDaily(int leftToGive, long bonusTimeLeftMs, int receivedDecrease);

    @Modifying
    @Query("""
        UPDATE character_recommendations
        SET left_to_give = :leftToGive, bonus_time_left_ms = :bonusTimeLeftMs,
            received = GREATEST(received - :receivedDecrease, 0)
        WHERE character_id NOT IN (:except)\
        """)
    void resetDailyExcept(int leftToGive, long bonusTimeLeftMs, int receivedDecrease, Collection<UUID> except);

    default void resetDaily(int leftToGive, long bonusTimeLeftMs, int receivedDecrease, Collection<UUID> except) {
        if (except.isEmpty()) {
            resetDaily(leftToGive, bonusTimeLeftMs, receivedDecrease);
        } else {
            resetDailyExcept(leftToGive, bonusTimeLeftMs, receivedDecrease, except);
        }
    }

    @Modifying
    @Query("""
        UPDATE character_recommendations
        SET left_to_give = :leftToGive, bonus_time_left_ms = :bonusTimeLeftMs,
            received = GREATEST(received - :receivedDecrease, 0)
        WHERE character_id = :characterId\
        """)
    void resetDaily(UUID characterId, int leftToGive, long bonusTimeLeftMs, int receivedDecrease);
}
