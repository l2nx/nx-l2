/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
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
