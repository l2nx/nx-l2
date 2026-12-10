/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character;

import app.l2nx.highfive.repository.character.model.CharacterPremium;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterPremiumRepository extends ListCrudRepository<CharacterPremium, UUID> {
    /** A write to a character not in memory, whose row may or may not exist. */
    @Modifying
    @Query("""
        INSERT INTO character_premiums (character_id, ends_at)
        VALUES (:characterId, :endsAt)
        ON CONFLICT (character_id) DO UPDATE SET ends_at = EXCLUDED.ends_at\
        """)
    void upsert(UUID characterId, Instant endsAt);
}
