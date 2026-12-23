/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character;

import app.l2nx.highfive.repository.character.model.CharacterVariable;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterVariableRepository extends ListCrudRepository<CharacterVariable, CharacterVariable.Key> {
    default List<CharacterVariable> findAllByCharacterId(UUID characterId) {
        return findAllByCharacterIds(List.of(characterId));
    }

    @Query("SELECT * FROM character_variables WHERE character_id IN (:characterIds) ORDER BY name")
    List<CharacterVariable> findAllByCharacterIds(Collection<UUID> characterIds);
}
