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

public interface CharacterKeyMappingRepository
        extends ListCrudRepository<CharacterKeyMapping, CharacterKeyMapping.Key> {
    default List<CharacterKeyMapping> findAllByCharacterId(UUID characterId) {
        return findAllByCharacterIds(List.of(characterId));
    }

    @Query("SELECT * FROM character_key_mappings WHERE character_id IN (:characterIds)")
    List<CharacterKeyMapping> findAllByCharacterIds(Collection<UUID> characterIds);
}
