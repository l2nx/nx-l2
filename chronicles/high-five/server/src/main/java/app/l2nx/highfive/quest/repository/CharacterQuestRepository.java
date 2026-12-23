/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterQuestRepository
        extends ListCrudRepository<CharacterQuestVariable, CharacterQuestVariable.Key> {
    default List<CharacterQuestVariable> findAllByCharacterId(UUID characterId) {
        return findAllByCharacterIds(List.of(characterId));
    }

    @Query("SELECT * FROM character_quests WHERE character_id IN (:characterIds)")
    List<CharacterQuestVariable> findAllByCharacterIds(Collection<UUID> characterIds);
}
