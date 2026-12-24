/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.manor.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.managers.CastleManorManager;
import app.l2nx.highfive.mechanics.siege.manor.SeedProduction;
import java.util.List;
import java.util.stream.Stream;
import lombok.Builder;

/**
 * What a manor sells in a period.
 *
 * @param readOnly without the button that leads to the purchase
 */
public record SeedProductionShown(int castleId, boolean readOnly, List<Row> rows) implements ViewEvent {
    /** Nothing for a castle without a manor, nor for the next period while its plan is not approved. */
    public static SeedProductionShown of(int castleId, boolean nextPeriod, boolean readOnly) {
        final CastleManorManager manor = CastleManorManager.getInstance();
        final List<SeedProduction> seeds =
                nextPeriod && !manor.isManorApproved() ? null : manor.getSeedProduction(castleId, nextPeriod);
        return new SeedProductionShown(
                castleId,
                readOnly,
                Stream.ofNullable(seeds)
                        .flatMap(List::stream)
                        .map(seed -> Row.builder()
                                .seedId(seed.getId())
                                .left(seed.getAmount())
                                .planned(seed.getStartAmount())
                                .price(seed.getPrice())
                                .traits(SeedTraits.of(manor.getSeed(seed.getId())))
                                .build())
                        .toList());
    }

    /** @param planned how many there were at the start of the period */
    @Builder(toBuilder = true)
    public record Row(int seedId, long left, long planned, long price, SeedTraits traits) {}
}
