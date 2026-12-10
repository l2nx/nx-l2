/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character;

import app.l2nx.highfive.repository.character.model.CharacterVariable;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterVariableRepository extends ListCrudRepository<CharacterVariable, CharacterVariable.Key> {
    @Query("SELECT * FROM character_variables WHERE character_id = :characterId ORDER BY name")
    List<CharacterVariable> findAllByCharacterId(UUID characterId);

    /** A write to a character not in memory, whose row may or may not exist. */
    @Modifying
    @Query("""
        INSERT INTO character_variables (character_id, name, content)
        VALUES (:characterId, :name, :content)
        ON CONFLICT (character_id, name) DO UPDATE SET content = EXCLUDED.content\
        """)
    void upsert(UUID characterId, String name, String content);
}
