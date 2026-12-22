/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExNevitAdventEffect;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExNevitAdventPointInfoPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExNevitAdventTimeChange;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExVitalityPointInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExVoteSystemInfo;
import app.l2nx.highfive.vitality.view.NevitBlessingShown;
import app.l2nx.highfive.vitality.view.NevitHuntShown;
import app.l2nx.highfive.vitality.view.NevitPointsShown;
import app.l2nx.highfive.vitality.view.RecommendationsShown;
import app.l2nx.highfive.vitality.view.VitalityShown;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class VitalityMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(NevitBlessingShown.class, event -> new ExNevitAdventEffect(event.secondsLeft())),
                shared(NevitHuntShown.class, event -> new ExNevitAdventTimeChange(event.secondsUsed(), event.paused())),
                shared(NevitPointsShown.class, event -> new ExNevitAdventPointInfoPacket(event.points())),
                shared(
                        RecommendationsShown.class,
                        event -> new ExVoteSystemInfo(
                                event.leftToGive(),
                                event.received(),
                                event.bonusSecondsLeft(),
                                event.bonusPercent(),
                                switch (event.bonusTime()) {
                                    case RUNNING -> 0;
                                    case PAUSED -> 1;
                                    case OVER -> 10;
                                })),
                shared(VitalityShown.class, event -> new ExVitalityPointInfo(event.points())));
    }
}
