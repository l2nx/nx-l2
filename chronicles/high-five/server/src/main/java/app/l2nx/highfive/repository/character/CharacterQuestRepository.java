/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character;

import app.l2nx.highfive.repository.character.model.CharacterQuestVariable;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterQuestRepository
        extends ListCrudRepository<CharacterQuestVariable, CharacterQuestVariable.Key> {
    @Query("SELECT * FROM character_quests WHERE character_id = :characterId")
    List<CharacterQuestVariable> findAllByCharacterId(UUID characterId);

    /** @return the state of every quest, in quest name order */
    @Query("""
        SELECT * FROM character_quests
        WHERE character_id = :characterId AND name = '<state>'
        ORDER BY quest_name\
        """)
    List<CharacterQuestVariable> findStates(UUID characterId);

    @Query("SELECT * FROM character_quests WHERE character_id = :characterId AND name <> '<state>'")
    List<CharacterQuestVariable> findVariables(UUID characterId);
}
