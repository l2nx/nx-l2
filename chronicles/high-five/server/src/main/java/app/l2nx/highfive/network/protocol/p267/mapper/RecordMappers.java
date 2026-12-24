/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExGetBossRecord;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SSQStatus;
import app.l2nx.highfive.raidboss.view.RaidPointsShown;
import app.l2nx.highfive.sevensigns.view.FestivalsShown;
import app.l2nx.highfive.sevensigns.view.SealForecastShown;
import app.l2nx.highfive.sevensigns.view.SealVotesShown;
import app.l2nx.highfive.sevensigns.view.StandingsShown;
import java.util.List;
import org.springframework.stereotype.Component;

/** The windows of the Seven Signs and of the points for raids. */
@Component
final class RecordMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(StandingsShown.class, SSQStatus::new),
                shared(FestivalsShown.class, SSQStatus::new),
                shared(SealVotesShown.class, SSQStatus::new),
                shared(SealForecastShown.class, SSQStatus::new),
                shared(RaidPointsShown.class, ExGetBossRecord::new));
    }
}
