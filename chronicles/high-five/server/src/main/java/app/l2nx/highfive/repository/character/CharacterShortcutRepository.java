/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character;

import app.l2nx.highfive.repository.character.model.CharacterShortcut;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

/**
 * An {@code ITEM} shortcut stores the item instance, so it goes with the item when the item is destroyed; every other
 * type stores its numeric target.
 */
public interface CharacterShortcutRepository extends ListCrudRepository<CharacterShortcut, CharacterShortcut.Key> {
    default List<CharacterShortcut> findAllByCharacterId(UUID characterId) {
        return findAllByCharacterIds(List.of(characterId));
    }

    @Query("SELECT * FROM character_shortcuts WHERE character_id IN (:characterIds)")
    List<CharacterShortcut> findAllByCharacterIds(Collection<UUID> characterIds);

    /** The shortcuts of every class of a character that is not loaded. */
    @Modifying
    @Query("DELETE FROM character_shortcuts WHERE character_id = (SELECT id FROM characters WHERE name = :name)")
    void deleteAllByCharacterName(String name);
}
