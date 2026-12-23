/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterMacroRepository extends ListCrudRepository<CharacterMacro, CharacterMacro.Key> {
    /** In the order they were made in, which the client shows. */
    default List<CharacterMacro> findAllByCharacterId(UUID characterId) {
        return findAllByCharacterIds(List.of(characterId));
    }

    @Query("SELECT * FROM character_macros WHERE character_id IN (:characterIds) ORDER BY macro_id")
    List<CharacterMacro> findAllByCharacterIds(Collection<UUID> characterIds);
}
