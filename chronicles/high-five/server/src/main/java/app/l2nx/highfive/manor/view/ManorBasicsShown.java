/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.manor.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.managers.CastleManorManager;
import java.util.List;
import lombok.Builder;

/**
 * The seeds of all manors with their reference prices.
 *
 * @param readOnly without the buttons that lead to the purchase and the sale
 */
public record ManorBasicsShown(boolean readOnly, List<Row> rows) implements ViewEvent {
    public static ManorBasicsShown of(boolean readOnly) {
        return new ManorBasicsShown(
                readOnly,
                CastleManorManager.getInstance().getCrops().stream()
                        .map(seed -> Row.builder()
                                .cropId(seed.getCropId())
                                .seedPrice(seed.getSeedReferencePrice())
                                .cropPrice(seed.getCropReferencePrice())
                                .traits(SeedTraits.of(seed))
                                .build())
                        .toList());
    }

    @Builder(toBuilder = true)
    public record Row(int cropId, int seedPrice, int cropPrice, SeedTraits traits) {}
}
