/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExHeroList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExOlympiadMatchEnd;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExOlympiadMatchList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExOlympiadMatchResult;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExOlympiadMode;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExOlympiadUserInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ObservationMode;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ObservationReturn;
import app.l2nx.highfive.olympiad.view.HeroesShown;
import app.l2nx.highfive.olympiad.view.OlympiadBattleLeft;
import app.l2nx.highfive.olympiad.view.OlympiadMatchDecided;
import app.l2nx.highfive.olympiad.view.OlympiadMatchesShown;
import app.l2nx.highfive.olympiad.view.OlympiadModeChanged;
import app.l2nx.highfive.olympiad.view.OlympiadParticipantShown;
import app.l2nx.highfive.teleport.view.ObservationEnded;
import app.l2nx.highfive.teleport.view.ObservationStarted;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class OlympiadMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(OlympiadMatchesShown.class, ExOlympiadMatchList::new),
                shared(OlympiadMatchDecided.class, ExOlympiadMatchResult::new),
                shared(OlympiadParticipantShown.class, ExOlympiadUserInfo::new),
                shared(OlympiadBattleLeft.class, _ -> ExOlympiadMatchEnd.STATIC_PACKET),
                shared(OlympiadModeChanged.class, ExOlympiadMode::new),
                shared(HeroesShown.class, ExHeroList::new),
                shared(ObservationStarted.class, ObservationMode::new),
                shared(ObservationEnded.class, ObservationReturn::new));
    }
}
