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
import app.l2nx.highfive.managers.CastleManorManager;
import app.l2nx.highfive.mechanics.siege.manor.SeedProduction;
import java.util.List;
import lombok.Builder;

/** The window in which the lord plans what the manor sells. */
public record SeedPlanShown(int castleId, List<Row> rows) implements ViewEvent {
    public static SeedPlanShown of(int castleId) {
        final CastleManorManager manor = CastleManorManager.getInstance();
        return new SeedPlanShown(
                castleId,
                manor.getSeedsForCastle(castleId).stream()
                        .map(seed -> Row.builder()
                                .seedId(seed.getSeedId())
                                .traits(SeedTraits.of(seed))
                                .limit(seed.getSeedLimit())
                                .cost(seed.getSeedReferencePrice())
                                .minPrice(seed.getSeedMinPrice())
                                .maxPrice(seed.getSeedMaxPrice())
                                .current(sale(manor.getSeedProduct(castleId, seed.getSeedId(), false)))
                                .next(sale(manor.getSeedProduct(castleId, seed.getSeedId(), true)))
                                .build())
                        .toList());
    }

    private static Sale sale(SeedProduction seed) {
        return seed == null ? null : new Sale(seed.getStartAmount(), seed.getPrice());
    }

    /**
     * @param limit how many may be sold
     * @param cost of one for the castle
     * @param current {@code null} when none is sold, like {@code next}
     */
    @Builder(toBuilder = true)
    public record Row(
            int seedId, SeedTraits traits, int limit, int cost, int minPrice, int maxPrice, Sale current, Sale next) {}

    public record Sale(long count, long price) {}
}
