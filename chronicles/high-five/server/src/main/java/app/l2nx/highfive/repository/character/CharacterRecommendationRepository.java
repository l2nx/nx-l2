/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character;

import app.l2nx.highfive.repository.character.model.CharacterRecommendation;
import java.time.LocalDate;
import java.util.Collection;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterRecommendationRepository extends ListCrudRepository<CharacterRecommendation, UUID> {
    /**
     * The daily reset of every stored character not reset on {@code day} yet: new recommendations to give, a new bonus
     * time, and the received count lowered by {@code receivedDecrease}, not below 0. Written again for the same day,
     * it changes nothing.
     */
    @Modifying
    @Query("""
        UPDATE character_recommendations
        SET left_to_give = :leftToGive, bonus_time_left_ms = :bonusTimeLeftMs,
            received = GREATEST(received - :receivedDecrease, 0), daily_reset_on = :day
        WHERE daily_reset_on IS DISTINCT FROM :day\
        """)
    void resetDaily(LocalDate day, int leftToGive, long bonusTimeLeftMs, int receivedDecrease);

    @Modifying
    @Query("""
        UPDATE character_recommendations
        SET left_to_give = :leftToGive, bonus_time_left_ms = :bonusTimeLeftMs,
            received = GREATEST(received - :receivedDecrease, 0), daily_reset_on = :day
        WHERE daily_reset_on IS DISTINCT FROM :day AND character_id NOT IN (:except)\
        """)
    void resetDailyExcept(
            LocalDate day, int leftToGive, long bonusTimeLeftMs, int receivedDecrease, Collection<UUID> except);

    default void resetDaily(
            LocalDate day, int leftToGive, long bonusTimeLeftMs, int receivedDecrease, Collection<UUID> except) {
        if (except.isEmpty()) {
            resetDaily(day, leftToGive, bonusTimeLeftMs, receivedDecrease);
        } else {
            resetDailyExcept(day, leftToGive, bonusTimeLeftMs, receivedDecrease, except);
        }
    }

    /** The daily reset of one character, as {@link #resetDaily(LocalDate, int, long, int)}. */
    @Modifying
    @Query("""
        UPDATE character_recommendations
        SET left_to_give = :leftToGive, bonus_time_left_ms = :bonusTimeLeftMs,
            received = GREATEST(received - :receivedDecrease, 0), daily_reset_on = :day
        WHERE character_id = :characterId AND daily_reset_on IS DISTINCT FROM :day\
        """)
    void resetDaily(UUID characterId, LocalDate day, int leftToGive, long bonusTimeLeftMs, int receivedDecrease);
}
