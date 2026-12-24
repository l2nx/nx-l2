/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.manor.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.CastleManorManager;
import java.util.List;
import lombok.Builder;

/** The window in which a manor sells its seeds. */
public record SeedsForSaleShown(long adena, int castleId, List<Offer> offers) implements ViewEvent {
    public static SeedsForSaleShown of(Player buyer, int castleId) {
        return new SeedsForSaleShown(
                buyer.getAdena(),
                castleId,
                CastleManorManager.getInstance().getSeedProduction(castleId, false).stream()
                        .filter(seed -> (seed.getAmount() > 0) && (seed.getPrice() > 0))
                        .map(seed -> new Offer(seed.getId(), seed.getAmount(), seed.getPrice()))
                        .toList());
    }

    @Builder(toBuilder = true)
    public record Offer(int seedId, long count, long price) {}
}
