/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.social;

import app.l2nx.highfive.repository.social.model.CharacterContact;
import app.l2nx.highfive.repository.social.model.CharacterContactName;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterContactRepository extends ListCrudRepository<CharacterContact, CharacterContact.Key> {
    @Query("SELECT * FROM character_contacts WHERE character_id = :characterId")
    List<CharacterContact> findAllByCharacterId(UUID characterId);

    @Query("""
        SELECT cc.contact_character_id, c.name
        FROM character_contacts cc
        JOIN characters c ON c.id = cc.contact_character_id
        WHERE cc.character_id = :characterId\
        """)
    List<CharacterContactName> findContactNames(UUID characterId);
}
