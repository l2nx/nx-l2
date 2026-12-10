/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.item.model;

import app.l2nx.highfive.entity.item.enums.ItemLocation;
import java.time.Instant;
import lombok.Builder;

/**
 * A stored item in the legacy terms of {@code Item}; the owner is not part of the row, every query names it.
 *
 * @param locationSlot paperdoll slot (PAPERDOLL, PET_EQUIP), sort order (INVENTORY), 0 elsewhere
 * @param mana shadow item mana, {@code -1} for an ordinary item
 * @param version of the stored row; {@code 0} for an item not stored yet
 */
@Builder(toBuilder = true)
public record ItemRow(
        int objectId,
        int itemId,
        long count,
        ItemLocation location,
        int locationSlot,
        int enchantLevel,
        int customType1,
        int customType2,
        int mana,
        Instant expiresAt,
        long version) {
    public static ItemRow of(int objectId, ItemEntity item) {
        return ItemRow.builder()
                .objectId(objectId)
                .itemId(item.itemTemplateId())
                .count(item.count())
                .location(item.location())
                .locationSlot(item.locationSlot() == null ? 0 : item.locationSlot())
                .enchantLevel(item.enchantLevel())
                .customType1(item.customType1())
                .customType2(item.customType2())
                .mana(item.manaLeft() == null ? -1 : item.manaLeft())
                .expiresAt(item.expiresAt())
                .version(item.version())
                .build();
    }
}
