/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character;

import app.l2nx.highfive.repository.character.model.CharacterSubclass;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterSubclassRepository extends ListCrudRepository<CharacterSubclass, CharacterSubclass.Key> {
    @Query("SELECT * FROM character_subclasses WHERE character_id = :characterId ORDER BY class_index")
    List<CharacterSubclass> findAllByCharacterId(UUID characterId);
}
