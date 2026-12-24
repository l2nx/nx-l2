/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.olympiad.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.mechanics.olympiad.OlympiadInfo;
import java.util.List;
import lombok.Builder;

/**
 * @param winnerSide 1 or 2; a match without a winner names one all the same
 */
@Builder(toBuilder = true)
public record OlympiadMatchDecided(boolean tie, int winnerSide, List<OlympiadInfo> winners, List<OlympiadInfo> losers)
        implements ViewEvent {
    /** @param winner 1 or 2, 0 when nobody won */
    public static OlympiadMatchDecided of(
            boolean tie, int winner, List<OlympiadInfo> first, List<OlympiadInfo> second) {
        return OlympiadMatchDecided.builder()
                .tie(tie)
                .winnerSide(winner == 2 ? 2 : 1)
                .winners(winner == 1 ? first : second)
                .losers(winner == 1 ? second : first)
                .build();
    }

    public int loserSide() {
        return 3 - winnerSide;
    }
}
