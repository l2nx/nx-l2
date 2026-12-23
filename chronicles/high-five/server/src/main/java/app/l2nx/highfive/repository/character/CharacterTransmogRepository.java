/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character;

import app.l2nx.highfive.repository.character.model.CharacterTransmog;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

/** Transmogrification unlocks, owned by a character or, when shared, by its account. */
public interface CharacterTransmogRepository extends ListCrudRepository<CharacterTransmog, CharacterTransmog.Key> {
    default List<CharacterTransmog> findAllByCharacterId(UUID characterId) {
        return findAllByCharacterIds(List.of(characterId));
    }

    @Query("""
        SELECT character_id, item_template_id FROM character_transmogs
        WHERE character_id IN (:characterIds)
        ORDER BY item_template_id\
        """)
    List<CharacterTransmog> findAllByCharacterIds(Collection<UUID> characterIds);

    /** @return the item template ids, ascending */
    @Query("""
        SELECT item_template_id FROM character_transmogs
        WHERE account_id = :accountId
        ORDER BY item_template_id\
        """)
    List<Integer> findByAccount(UUID accountId);

    @Modifying
    @Query("""
        INSERT INTO character_transmogs (account_id, item_template_id)
        VALUES (:accountId, :itemTemplateId)
        ON CONFLICT (character_id, account_id, item_template_id) DO NOTHING\
        """)
    void addForAccount(UUID accountId, int itemTemplateId);

    /** The unlocks already stored stay as they are. */
    default void addForAccount(UUID accountId, Collection<Integer> itemTemplateIds) {
        itemTemplateIds.forEach(itemTemplateId -> addForAccount(accountId, itemTemplateId));
    }
}
