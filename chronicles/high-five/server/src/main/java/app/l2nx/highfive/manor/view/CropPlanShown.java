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
import app.l2nx.highfive.mechanics.siege.manor.CropProcure;
import java.util.List;
import lombok.Builder;

/** The window in which the lord plans what the manor buys. */
public record CropPlanShown(int castleId, List<Row> rows) implements ViewEvent {
    public static CropPlanShown of(int castleId) {
        final CastleManorManager manor = CastleManorManager.getInstance();
        return new CropPlanShown(
                castleId,
                manor.getSeedsForCastle(castleId).stream()
                        .map(seed -> Row.builder()
                                .cropId(seed.getCropId())
                                .traits(SeedTraits.of(seed))
                                .limit(seed.getCropLimit())
                                .minPrice(seed.getCropMinPrice())
                                .maxPrice(seed.getCropMaxPrice())
                                .current(purchase(manor.getCropProcure(castleId, seed.getCropId(), false)))
                                .next(purchase(manor.getCropProcure(castleId, seed.getCropId(), true)))
                                .build())
                        .toList());
    }

    private static Purchase purchase(CropProcure crop) {
        return crop == null ? null : new Purchase(crop.getStartAmount(), crop.getPrice(), crop.getReward());
    }

    /**
     * @param limit how many may be bought
     * @param current {@code null} when none is bought, like {@code next}
     */
    @Builder(toBuilder = true)
    public record Row(
            int cropId, SeedTraits traits, int limit, int minPrice, int maxPrice, Purchase current, Purchase next) {}

    /** @param reward 1 or 2 */
    public record Purchase(long count, long price, int reward) {}
}
