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
    /**
     * A grant to a character not in memory, whose row may or may not exist; a grant already written is left as it is.
     */
    @Modifying
    @Query("""
        INSERT INTO character_premiums (character_id, ends_at, grant_id)
        VALUES (:characterId, :endsAt, :grantId)
        ON CONFLICT (character_id) DO UPDATE SET ends_at = EXCLUDED.ends_at, grant_id = EXCLUDED.grant_id
        WHERE character_premiums.grant_id IS DISTINCT FROM EXCLUDED.grant_id\
        """)
    void upsert(UUID characterId, UUID grantId, Instant endsAt);
}
