/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.vitality.view.NevitBlessingShown;
import app.l2nx.highfive.vitality.view.NevitHuntShown;
import app.l2nx.highfive.vitality.view.NevitPointsShown;
import app.l2nx.highfive.vitality.view.RecommendationsShown;
import app.l2nx.highfive.vitality.view.VitalityShown;
import app.l2nx.protocol.game.p557.wire.SExNavitAdventEffect;
import app.l2nx.protocol.game.p557.wire.SExNavitAdventPointInfo;
import app.l2nx.protocol.game.p557.wire.SExNavitAdventTimeChange;
import app.l2nx.protocol.game.p557.wire.SExVitalityPointInfo;
import app.l2nx.protocol.game.p557.wire.SExVoteSystemInfo;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class VitalityMappers implements P557Table {
    /** As the High Five client: it stops the clock at four hours. */
    private static final int MOST_HUNTING_SECONDS = 14_400;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(NevitBlessingShown.class, event -> new SExNavitAdventEffect(event.secondsLeft())),
                shared(
                        NevitHuntShown.class,
                        event -> new SExNavitAdventTimeChange(
                                !event.paused(), Math.min(event.secondsUsed(), MOST_HUNTING_SECONDS))),
                shared(NevitPointsShown.class, event -> new SExNavitAdventPointInfo(event.points())),
                shared(
                        RecommendationsShown.class,
                        event -> SExVoteSystemInfo.builder()
                                .leftToGive(event.leftToGive())
                                .received(event.received())
                                .bonusSeconds(event.bonusSecondsLeft())
                                .bonusPercent(event.bonusPercent())
                                .bonusState(
                                        switch (event.bonusTime()) {
                                            case RUNNING, OVER -> 0;
                                            case PAUSED -> 1;
                                        })
                                .build()),
                shared(VitalityShown.class, event -> new SExVitalityPointInfo(event.points())));
    }
}
