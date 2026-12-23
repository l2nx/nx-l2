/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;
import lombok.Builder;

/**
 * The player has used an attribute stone and chooses the item for it.
 *
 * @param stones how many of them the player has
 * @param level the highest level the stone raises an attribute to
 * @param itemHandles what can carry an attribute
 */
@Builder(toBuilder = true)
public record AttributeWindowShown(
        int stoneTemplateId, long stones, byte attribute, int level, List<Integer> itemHandles) implements ViewEvent {
    public AttributeWindowShown {
        itemHandles = List.copyOf(itemHandles);
    }
}
