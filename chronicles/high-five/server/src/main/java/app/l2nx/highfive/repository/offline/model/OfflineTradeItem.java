/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.offline.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/** Keyed by the natural key: the identity column of the table is never mapped. */
@Table("character_offline_trade_items")
@Builder(toBuilder = true)
public record OfflineTradeItem(@Id @Embedded.Nullable Key id, long itemCount, long price, int sortOrder) {
    /**
     * @param itemId item listed by a SELL or PACKAGE_SELL store, {@code null} for the other stores
     * @param targetId item template of a BUY store, skill of a SELL_BUFFS store, recipe of a MANUFACTURE store;
     *     {@code null} for an item listed by instance
     */
    @Builder(toBuilder = true)
    public record Key(UUID characterId, UUID itemId, Integer targetId) {}
}
