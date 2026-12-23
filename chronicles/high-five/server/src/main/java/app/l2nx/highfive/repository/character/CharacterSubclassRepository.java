/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character;

import app.l2nx.highfive.repository.character.model.CharacterSubclass;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterSubclassRepository extends ListCrudRepository<CharacterSubclass, CharacterSubclass.Key> {
    default List<CharacterSubclass> findAllByCharacterId(UUID characterId) {
        return findAllByCharacterIds(List.of(characterId));
    }

    @Query("SELECT * FROM character_subclasses WHERE character_id IN (:characterIds) ORDER BY class_index")
    List<CharacterSubclass> findAllByCharacterIds(Collection<UUID> characterIds);
}
