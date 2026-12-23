/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character;

import app.l2nx.highfive.repository.character.model.CharacterPremiumItem;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

/** Items waiting for the character to withdraw them; the delivery inserts the rows outside the server. */
public interface CharacterPremiumItemRepository
        extends ListCrudRepository<CharacterPremiumItem, CharacterPremiumItem.Key> {
    default List<CharacterPremiumItem> findAllByCharacterId(UUID characterId) {
        return findAllByCharacterIds(List.of(characterId));
    }

    @Query("SELECT * FROM character_premium_items WHERE character_id IN (:characterIds) ORDER BY item_num")
    List<CharacterPremiumItem> findAllByCharacterIds(Collection<UUID> characterIds);
}
