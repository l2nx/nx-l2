/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.recipe.WorkshopOffer;
import lombok.Builder;

/** A recipe in the workshop of another player, whose MP it takes. */
@Builder(toBuilder = true)
public record WorkshopCraftShown(int masterHandle, WorkshopOffer offer, int mp, int maxMp) implements ViewEvent {
    public static WorkshopCraftShown of(Player master, WorkshopOffer offer) {
        return builder()
                .masterHandle(master.getObjectId())
                .offer(offer)
                .mp((int) master.getCurrentMp())
                .maxMp(master.getMaxMp())
                .build();
    }
}
