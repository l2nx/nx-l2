/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.duel.view.DuelAsked;
import app.l2nx.highfive.duel.view.DuelEnded;
import app.l2nx.highfive.duel.view.DuelReady;
import app.l2nx.highfive.duel.view.DuelStarted;
import app.l2nx.highfive.duel.view.OpponentShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExDuelAskStart;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExDuelEnd;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExDuelReady;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExDuelStart;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExDuelUpdateUserInfo;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class DuelMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(DuelAsked.class, ExDuelAskStart::new),
                shared(DuelReady.class, event -> new ExDuelReady(event.party())),
                shared(DuelStarted.class, event -> new ExDuelStart(event.party())),
                shared(DuelEnded.class, event -> new ExDuelEnd(event.party())),
                shared(OpponentShown.class, ExDuelUpdateUserInfo::new));
    }
}
