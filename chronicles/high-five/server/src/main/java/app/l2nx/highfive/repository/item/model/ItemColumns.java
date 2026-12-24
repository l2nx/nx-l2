/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.item.model;

import app.l2nx.highfive.entity.item.enums.ItemLocation;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

/**
 * A row of {@code items} column by column; the one form every insert of an item writes.
 *
 * @param ownerId {@code null} for an item in a mail
 * @param mailId {@code null} for an item a character or clan holds
 * @param locationSlot {@code null} outside the inventory, the paperdoll and the pet's equipment
 * @param manaLeft {@code null} for an item without mana
 * @param expiresAt {@code null} for an item without a time limit
 */
@Builder(toBuilder = true)
public record ItemColumns(
        UUID id,
        UUID ownerId,
        UUID mailId,
        int itemTemplateId,
        long count,
        ItemLocation location,
        Integer locationSlot,
        int enchantLevel,
        int customType1,
        int customType2,
        Integer manaLeft,
        Instant expiresAt,
        Integer transmogId) {
    public static ItemColumns of(UUID id, UUID ownerId, ItemRow row) {
        return ItemColumns.builder()
                .id(id)
                .ownerId(ownerId)
                .itemTemplateId(row.itemTemplateId())
                .count(row.count())
                .location(row.location())
                .locationSlot(storedSlot(row.location(), row.locationSlot()))
                .enchantLevel(row.enchantLevel())
                .customType1(row.customType1())
                .customType2(row.customType2())
                .manaLeft(storedMana(row.mana()))
                .expiresAt(row.expiresAt())
                .transmogId(row.transmogId())
                .build();
    }

    public static Integer storedSlot(ItemLocation location, int slot) {
        return switch (location) {
            case INVENTORY, PAPERDOLL, PET_EQUIP -> slot;
            default -> null;
        };
    }

    public static Integer storedMana(int mana) {
        return mana < 0 ? null : (Integer) mana;
    }
}
