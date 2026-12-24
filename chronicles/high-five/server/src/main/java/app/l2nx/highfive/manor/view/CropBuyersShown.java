/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.manor.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.CastleManorManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.manor.CropProcure;
import java.util.List;
import java.util.stream.Stream;
import lombok.Builder;

/** The manors that buy a crop now. */
public record CropBuyersShown(int cropId, List<Row> rows) implements ViewEvent {
    public static CropBuyersShown of(int cropId) {
        return new CropBuyersShown(
                cropId,
                CastleManager.getInstance().getCastles().stream()
                        .map(Castle::getResidenceId)
                        .sorted()
                        .flatMap(castleId -> row(castleId, cropId))
                        .toList());
    }

    private static Stream<Row> row(int castleId, int cropId) {
        final CropProcure wanted = CastleManorManager.getInstance().getCropProcure(castleId, cropId, false);
        return (wanted == null) || (wanted.getAmount() <= 0)
                ? Stream.empty()
                : Stream.of(new Row(castleId, wanted.getAmount(), wanted.getPrice(), wanted.getReward()));
    }

    /** @param reward 1 or 2 */
    @Builder(toBuilder = true)
    public record Row(int castleId, long left, long price, int reward) {}
}
