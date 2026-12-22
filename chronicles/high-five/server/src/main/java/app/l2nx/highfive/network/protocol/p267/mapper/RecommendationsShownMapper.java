/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExVoteSystemInfo;
import app.l2nx.highfive.vitality.view.RecommendationsShown;
import org.springframework.stereotype.Component;

@Component
public final class RecommendationsShownMapper implements OutboundMapper<RecommendationsShown> {
    @Override
    public Class<RecommendationsShown> eventType() {
        return RecommendationsShown.class;
    }

    @Override
    public ExVoteSystemInfo map(RecommendationsShown event, GameClient viewer) {
        return new ExVoteSystemInfo(
                event.leftToGive(),
                event.received(),
                event.bonusSecondsLeft(),
                event.bonusPercent(),
                switch (event.bonusTime()) {
                    case RUNNING -> 0;
                    case PAUSED -> 1;
                    case OVER -> 10;
                });
    }
}
