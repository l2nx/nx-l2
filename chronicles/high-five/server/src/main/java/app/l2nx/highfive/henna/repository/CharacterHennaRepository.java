/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.henna.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterHennaRepository extends ListCrudRepository<CharacterHenna, CharacterHenna.Key> {
    default List<CharacterHenna> findAllByCharacterId(UUID characterId) {
        return findAllByCharacterIds(List.of(characterId));
    }

    @Query("SELECT * FROM character_hennas WHERE character_id IN (:characterIds) ORDER BY slot")
    List<CharacterHenna> findAllByCharacterIds(Collection<UUID> characterIds);
}
