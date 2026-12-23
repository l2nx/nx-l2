/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character;

import app.l2nx.highfive.repository.character.model.CharacterItemReuse;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterItemReuseRepository extends ListCrudRepository<CharacterItemReuse, CharacterItemReuse.Key> {
    default List<CharacterItemReuse> findAllByCharacterId(UUID characterId) {
        return findAllByCharacterIds(List.of(characterId));
    }

    @Query("SELECT * FROM character_item_reuse_saves WHERE character_id IN (:characterIds)")
    List<CharacterItemReuse> findAllByCharacterIds(Collection<UUID> characterIds);
}
