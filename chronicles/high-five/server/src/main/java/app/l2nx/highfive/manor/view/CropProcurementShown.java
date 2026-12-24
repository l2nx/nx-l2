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
import java.util.stream.Stream;
import lombok.Builder;

/**
 * What a manor buys in a period.
 *
 * @param readOnly without the button that leads to the sale
 */
public record CropProcurementShown(int castleId, boolean readOnly, List<Row> rows) implements ViewEvent {
    /** Nothing for a castle without a manor, nor for the next period while its plan is not approved. */
    public static CropProcurementShown of(int castleId, boolean nextPeriod, boolean readOnly) {
        final CastleManorManager manor = CastleManorManager.getInstance();
        final List<CropProcure> crops =
                nextPeriod && !manor.isManorApproved() ? null : manor.getCropProcure(castleId, nextPeriod);
        return new CropProcurementShown(
                castleId,
                readOnly,
                Stream.ofNullable(crops)
                        .flatMap(List::stream)
                        .map(crop -> Row.builder()
                                .cropId(crop.getId())
                                .left(crop.getAmount())
                                .planned(crop.getStartAmount())
                                .price(crop.getPrice())
                                .reward(crop.getReward())
                                .traits(SeedTraits.of(manor.getSeedByCrop(crop.getId())))
                                .build())
                        .toList());
    }

    /**
     * @param planned how many it wanted at the start of the period
     * @param reward 1 or 2
     */
    @Builder(toBuilder = true)
    public record Row(int cropId, long left, long planned, long price, int reward, SeedTraits traits) {}
}
