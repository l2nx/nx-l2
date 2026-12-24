/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AgitDecoInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowFortressSiegeInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SiegeAttackerList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SiegeDefenderList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SiegeInfo;
import app.l2nx.highfive.residence.view.ClanHallDecorationShown;
import app.l2nx.highfive.siege.view.FortressSiegeShown;
import app.l2nx.highfive.siege.view.SiegeAttackersShown;
import app.l2nx.highfive.siege.view.SiegeDefendersShown;
import app.l2nx.highfive.siege.view.SiegeShown;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class SiegeMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(SiegeShown.class, SiegeInfo::new),
                shared(SiegeAttackersShown.class, SiegeAttackerList::new),
                shared(SiegeDefendersShown.class, SiegeDefenderList::new),
                shared(FortressSiegeShown.class, ExShowFortressSiegeInfo::new),
                shared(ClanHallDecorationShown.class, AgitDecoInfo::new));
    }
}
