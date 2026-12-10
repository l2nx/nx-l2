/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.highfive.character.repository.ItemsPart;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

/**
 * @param player the player whose memory the parts read, so a late logout of an older player of the same character
 *     leaves the aggregate of a newer one alone
 */
@Builder(toBuilder = true)
public record CharacterAggregate(UUID id, Player player, List<AggregatePart<?, ?>> parts) implements Aggregate {
    public static final String TYPE = "character";

    public CharacterAggregate {
        parts = List.copyOf(parts);
    }

    @Override
    public String type() {
        return TYPE;
    }

    /** The items part, which a value transaction tells the rows it committed. */
    // The parts list is untyped; the part found by the items table is always an ItemEntity part.
    @SuppressWarnings("unchecked")
    public AggregatePart<UUID, ItemEntity> items() {
        return (AggregatePart<UUID, ItemEntity>) parts.stream()
                .filter(part -> part.table().equals(ItemsPart.TABLE))
                .findFirst()
                .orElseThrow();
    }
}
