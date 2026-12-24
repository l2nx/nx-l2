/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.PremiumItems;
import java.util.List;
import lombok.Builder;

/** The items an NPC keeps for the player, bought or given from outside of the game. */
public record PremiumItemsShown(int ownerHandle, List<Row> rows) implements ViewEvent {
    /** @param number the client names to take it */
    @Builder(toBuilder = true)
    public record Row(int number, int itemTemplateId, long count, String sender) {}

    public static PremiumItemsShown of(Player player) {
        return new PremiumItemsShown(
                player.getObjectId(),
                PremiumItems.of(player).entrySet().stream()
                        .map(entry -> Row.builder()
                                .number(entry.getKey())
                                .itemTemplateId(entry.getValue().getItemId())
                                .count(entry.getValue().getCount())
                                .sender(entry.getValue().getSender())
                                .build())
                        .toList());
    }
}
