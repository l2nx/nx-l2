/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.item.model;

import java.time.Instant;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/**
 * The stock left of a product with limited stock.
 *
 * @param restocksAt {@code null} when no restock is pending
 */
@Table("buylist_stocks")
@Builder(toBuilder = true)
public record BuylistStock(@Id @Embedded.Nullable Key id, long stockCount, Instant restocksAt) {
    @Builder(toBuilder = true)
    public record Key(int buylistId, int itemTemplateId) {}
}
