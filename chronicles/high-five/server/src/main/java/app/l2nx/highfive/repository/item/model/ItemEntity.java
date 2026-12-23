/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.item.model;

import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.repository.pet.model.PetEntity;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.MappedCollection;
import org.springframework.data.relational.core.mapping.Table;

/**
 * An {@code items} row with its augmentation, elementals, variables, pet and place on the ground. A save writes them under the row
 * version: the row alone, or all of it when one of the others has changed.
 *
 * @param ownerId {@code null} for an item in a mail or on the ground
 * @param locationSlot {@code null} outside the inventory, the paperdoll and the pet's equipment
 * @param ground {@code null} unless the item lies where a restart brings it back
 * @param version {@code 0} for an item created in memory, which saves as an insert; a stored row has 1 or more
 */
@Table("items")
@Builder(toBuilder = true)
public record ItemEntity(
        @Id UUID id,
        UUID ownerId,
        UUID mailId,
        int itemTemplateId,
        long count,
        ItemLocation location,
        Integer locationSlot,
        int enchantLevel,
        @Column("custom_type1") int customType1,
        @Column("custom_type2") int customType2,
        Integer manaLeft,
        Instant expiresAt,
        @Version long version,
        @MappedCollection(idColumn = "item_id") ItemAugmentation augmentation,
        @MappedCollection(idColumn = "item_id") Set<ItemElemental> elementals,
        @MappedCollection(idColumn = "item_id") Set<ItemVariable> variables,
        @MappedCollection(idColumn = "item_id") PetEntity pet,
        @MappedCollection(idColumn = "item_id") GroundPlace ground) {
    public ItemEntity {
        elementals = elementals == null ? Set.of() : Set.copyOf(elementals);
        variables = variables == null ? Set.of() : Set.copyOf(variables);
    }

    /** Whether the rows beside the one of the item are the same. */
    public boolean hasTheChildrenOf(ItemEntity other) {
        return Objects.equals(augmentation, other.augmentation)
                && elementals.equals(other.elementals)
                && variables.equals(other.variables)
                && Objects.equals(pet, other.pet)
                && Objects.equals(ground, other.ground);
    }

    /**
     * What this item is without its bad attributes: with those of the stored one, where it is now or, when that is no
     * place, in the warehouse of its owner, where the player finds it.
     */
    public List<ItemEntity> bases(ItemEntity stored) {
        final ItemEntity attributes = stored == null
                ? ItemEntity.builder().id(id).itemTemplateId(itemTemplateId).build()
                : stored;
        final ItemEntity here = attributes.toBuilder()
                .ownerId(ownerId)
                .mailId(mailId)
                .count(count)
                .location(location)
                .locationSlot(locationSlot)
                .ground(ground)
                .version(version)
                .build();
        return List.of(
                here,
                here.toBuilder()
                        .mailId(null)
                        .location(ItemLocation.WAREHOUSE)
                        .locationSlot(null)
                        .ground(null)
                        .build());
    }

    /** Without children: the caller adds what the item holds. */
    public static ItemEntity of(ItemColumns columns, long version) {
        return ItemEntity.builder()
                .id(columns.id())
                .ownerId(columns.ownerId())
                .mailId(columns.mailId())
                .itemTemplateId(columns.itemTemplateId())
                .count(columns.count())
                .location(columns.location())
                .locationSlot(columns.locationSlot())
                .enchantLevel(columns.enchantLevel())
                .customType1(columns.customType1())
                .customType2(columns.customType2())
                .manaLeft(columns.manaLeft())
                .expiresAt(columns.expiresAt())
                .version(version)
                .build();
    }
}
