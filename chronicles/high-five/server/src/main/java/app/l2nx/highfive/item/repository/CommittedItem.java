/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item.repository;

import app.l2nx.engine.core.persistence.value.item.CommittedItemRow;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.repository.item.model.ItemAugmentation;
import app.l2nx.highfive.repository.item.model.ItemElemental;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.item.model.ItemVariable;
import app.l2nx.highfive.repository.pet.model.PetEntity;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.Builder;

/**
 * @param count {@code 0} when the transaction deleted the row: all of it left
 * @param locationSlot {@code null} outside the inventory and the paperdoll
 * @param arrived the signed count the transaction moved into the row; {@code null} for a row read back outside the
 *     transaction (a replay), where only its state is known
 * @param version of the row after the transaction; {@code 0} for a deleted row
 * @param pet {@code null} unless the item is a pet control item with a stored pet
 */
@Builder(toBuilder = true)
public record CommittedItem(
        UUID itemId,
        UUID ownerId,
        ItemLocation location,
        Integer locationSlot,
        int itemTemplateId,
        long count,
        int enchantLevel,
        int customType1,
        int customType2,
        Integer manaLeft,
        Instant expiresAt,
        Integer augmentationId,
        List<ItemElemental> elementals,
        Map<String, String> variables,
        PetEntity pet,
        Long arrived,
        long version)
        implements CommittedItemRow {
    public CommittedItem {
        elementals = List.copyOf(elementals);
        variables = variables == null ? Map.of() : Map.copyOf(variables);
    }

    /** The row as the character's load reads it. */
    public ItemEntity entity() {
        final Set<ItemVariable> rows = new HashSet<>();
        variables.forEach((name, content) ->
                rows.add(ItemVariable.builder().name(name).content(content).build()));
        return ItemEntity.builder()
                .id(itemId)
                .ownerId(ownerId)
                .itemTemplateId(itemTemplateId)
                .count(count)
                .location(location)
                .locationSlot(locationSlot)
                .enchantLevel(enchantLevel)
                .customType1(customType1)
                .customType2(customType2)
                .manaLeft(manaLeft)
                .expiresAt(expiresAt)
                .version(version)
                .augmentation(augmentationId == null ? null : new ItemAugmentation(augmentationId))
                .elementals(Set.copyOf(elementals))
                .variables(rows)
                .pet(pet)
                .build();
    }

    public boolean deleted() {
        return count == 0;
    }
}
