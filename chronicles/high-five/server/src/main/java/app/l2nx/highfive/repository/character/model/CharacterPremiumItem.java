/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

@Table("character_premium_items")
@Builder(toBuilder = true)
public record CharacterPremiumItem(
        @Id @Embedded.Nullable Key id,
        int itemTemplateId,
        @Column("item_count") long count,
        String senderName) {
    /** @param itemNum the number the client withdraws the item by */
    @Builder(toBuilder = true)
    public record Key(UUID characterId, int itemNum) {}
}
