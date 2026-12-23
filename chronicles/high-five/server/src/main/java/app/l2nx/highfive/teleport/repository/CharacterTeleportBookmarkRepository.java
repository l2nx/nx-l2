/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.teleport.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterTeleportBookmarkRepository
        extends ListCrudRepository<CharacterTeleportBookmark, CharacterTeleportBookmark.Key> {
    default List<CharacterTeleportBookmark> findAllByCharacterId(UUID characterId) {
        return findAllByCharacterIds(List.of(characterId));
    }

    @Query("SELECT * FROM character_teleport_bookmarks WHERE character_id IN (:characterIds) ORDER BY bookmark_id")
    List<CharacterTeleportBookmark> findAllByCharacterIds(Collection<UUID> characterIds);
}
