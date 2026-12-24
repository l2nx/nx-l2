/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.minigame.view.BlockCheckerShown;
import app.l2nx.highfive.minigame.view.ColiseumKillsShown;
import app.l2nx.highfive.minigame.view.ColiseumRecordShown;
import app.l2nx.highfive.minigame.view.EventRankingShown;
import app.l2nx.highfive.minigame.view.MatchLeft;
import app.l2nx.highfive.minigame.view.MatchPointsShown;
import app.l2nx.highfive.minigame.view.MatchScoresShown;
import app.l2nx.highfive.minigame.view.MonsterRaceShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBlockUpSet;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBrLoadEventTopRankers;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPVPMatchCCMyRecord;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPVPMatchCCRecord;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPVPMatchCCRetire;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPVPMatchRecord;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPVPMatchUserDie;
import app.l2nx.highfive.network.protocol.p267.serverpackets.MonRaceInfo;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class MinigameMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(EventRankingShown.class, ExBrLoadEventTopRankers::new),
                shared(BlockCheckerShown.Teams.class, ExBlockUpSet::new),
                shared(BlockCheckerShown.Joined.class, ExBlockUpSet::new),
                shared(BlockCheckerShown.Left.class, ExBlockUpSet::new),
                shared(BlockCheckerShown.StartsIn.class, ExBlockUpSet::new),
                shared(BlockCheckerShown.ReadyAsked.class, ExBlockUpSet::new),
                shared(BlockCheckerShown.TeamChanged.class, ExBlockUpSet::new),
                shared(BlockCheckerShown.Closed.class, ExBlockUpSet::new),
                shared(BlockCheckerShown.PointsOfPlayer.class, ExBlockUpSet::new),
                shared(BlockCheckerShown.Ended.class, ExBlockUpSet::new),
                shared(BlockCheckerShown.Points.class, ExBlockUpSet::new),
                shared(MatchScoresShown.class, ExPVPMatchCCRecord::new),
                shared(MatchPointsShown.class, ExPVPMatchCCMyRecord::new),
                shared(MatchLeft.class, _ -> ExPVPMatchCCRetire.STATIC),
                shared(ColiseumRecordShown.class, ExPVPMatchRecord::new),
                shared(ColiseumKillsShown.class, ExPVPMatchUserDie::new),
                shared(MonsterRaceShown.class, MonRaceInfo::new));
    }
}
