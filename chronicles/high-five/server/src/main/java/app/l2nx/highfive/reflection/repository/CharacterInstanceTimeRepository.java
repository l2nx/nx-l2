/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterInstanceTimeRepository
        extends ListCrudRepository<CharacterInstanceTime, CharacterInstanceTime.Key> {
    @Query("SELECT * FROM character_instance_times WHERE character_id = :characterId")
    List<CharacterInstanceTime> findAllByCharacterId(UUID characterId);

    /** For a character not in memory, whose row may or may not exist. */
    @Modifying
    @Query("""
        INSERT INTO character_instance_times (character_id, instance_template_id, reenter_at)
        VALUES (:characterId, :templateId, :reenterAt)
        ON CONFLICT (character_id, instance_template_id) DO UPDATE SET reenter_at = EXCLUDED.reenter_at\
        """)
    void upsert(UUID characterId, int templateId, Instant reenterAt);

    /** Every character's: runs at start, before any character is loaded. */
    @Modifying
    @Query("DELETE FROM character_instance_times WHERE reenter_at <= :now")
    void deleteExpired(Instant now);
}
