/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.item.model;

import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.repository.pet.model.PetEntity;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import lombok.Builder;

/**
 * What is stored of an item as {@code Item} holds it: the owner as a handle, no value as {@code 0} or {@code -1}.
 * {@code ItemEntity} is the same as the database has it. Without the version of the row, which changes with every save.
 *
 * @param ownerId handle, {@code 0} for nobody
 * @param locationSlot paperdoll slot (PAPERDOLL, PET_EQUIP), sort order (INVENTORY), 0 elsewhere
 * @param mana shadow item mana, {@code -1} for an ordinary item
 * @param pet of a pet control item whose pet was ever kept
 * @param ground {@code null} unless the item lies where a restart brings it back
 */
@Builder(toBuilder = true)
public record ItemRow(
        int itemTemplateId,
        int ownerId,
        long count,
        ItemLocation location,
        int locationSlot,
        int enchantLevel,
        int customType1,
        int customType2,
        int mana,
        Instant expiresAt,
        Integer augmentationId,
        Set<ItemElemental> elementals,
        Set<ItemVariable> variables,
        PetEntity pet,
        GroundPlace ground) {
    public ItemRow {
        elementals = elementals == null ? Set.of() : Set.copyOf(elementals);
        variables = variables == null ? Set.of() : Set.copyOf(variables);
    }

    /** Without the place on the ground: an item that is loaded lies there only once it is put back. */
    public static ItemRow of(int ownerId, ItemEntity item) {
        return ItemRow.builder()
                .itemTemplateId(item.itemTemplateId())
                .ownerId(ownerId)
                .count(item.count())
                .location(item.location())
                .locationSlot(item.locationSlot() == null ? 0 : item.locationSlot())
                .enchantLevel(item.enchantLevel())
                .customType1(item.customType1())
                .customType2(item.customType2())
                .mana(item.manaLeft() == null ? -1 : item.manaLeft())
                .expiresAt(item.expiresAt())
                .augmentationId(
                        item.augmentation() == null ? null : item.augmentation().augmentationId())
                .elementals(item.elementals())
                .variables(item.variables())
                .pet(item.pet())
                .build();
    }

    /** The row and its children as the database has them. */
    public ItemEntity toEntity(UUID itemId, UUID ownerId, long version) {
        return ItemEntity.of(ItemColumns.of(itemId, ownerId, this), version).toBuilder()
                .augmentation(augmentation())
                .elementals(elementals)
                .variables(variables)
                .pet(pet)
                .ground(ground)
                .build();
    }

    /** Whether {@code saved} says the same, without building it: most items do not change between two saves. */
    public boolean isStoredAs(ItemEntity saved, UUID itemId, UUID ownerId, long version) {
        return (saved.version() == version)
                && (saved.count() == count)
                && (saved.location() == location)
                && (saved.enchantLevel() == enchantLevel)
                && (saved.itemTemplateId() == itemTemplateId)
                && (saved.customType1() == customType1)
                && (saved.customType2() == customType2)
                && saved.id().equals(itemId)
                && Objects.equals(saved.ownerId(), ownerId)
                && (saved.mailId() == null)
                && Objects.equals(saved.locationSlot(), ItemColumns.storedSlot(location, locationSlot))
                && Objects.equals(saved.manaLeft(), ItemColumns.storedMana(mana))
                && Objects.equals(saved.expiresAt(), expiresAt)
                && Objects.equals(saved.augmentation(), augmentation())
                && saved.elementals().equals(elementals)
                && saved.variables().equals(variables)
                && Objects.equals(saved.pet(), pet)
                && Objects.equals(saved.ground(), ground);
    }

    private ItemAugmentation augmentation() {
        return augmentationId == null ? null : new ItemAugmentation(augmentationId);
    }
}
