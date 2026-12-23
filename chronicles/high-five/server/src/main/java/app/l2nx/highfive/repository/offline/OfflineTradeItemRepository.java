/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.offline;

import app.l2nx.highfive.repository.offline.model.OfflineTradeItem;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface OfflineTradeItemRepository extends ListCrudRepository<OfflineTradeItem, OfflineTradeItem.Key> {
    default List<OfflineTradeItem> findAllByCharacterId(UUID characterId) {
        return findAllByCharacterIds(List.of(characterId));
    }

    @Query("""
        SELECT character_id, item_id, target_id, item_count, price, sort_order FROM character_offline_trade_items
        WHERE character_id IN (:characterIds)
        ORDER BY sort_order\
        """)
    List<OfflineTradeItem> findAllByCharacterIds(Collection<UUID> characterIds);
}
