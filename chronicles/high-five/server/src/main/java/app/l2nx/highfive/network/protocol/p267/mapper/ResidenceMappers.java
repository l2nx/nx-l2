/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowAgitInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowCastleInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowFortressInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowFortressMapInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowSeedMapInfo;
import app.l2nx.highfive.residence.view.CastlesShown;
import app.l2nx.highfive.residence.view.ClanHallsShown;
import app.l2nx.highfive.residence.view.FortressMapShown;
import app.l2nx.highfive.residence.view.FortressesShown;
import app.l2nx.highfive.residence.view.SeedsShown;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class ResidenceMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(CastlesShown.class, ExShowCastleInfo::new),
                shared(ClanHallsShown.class, ExShowAgitInfo::new),
                shared(FortressMapShown.class, ExShowFortressMapInfo::new),
                shared(FortressesShown.class, ExShowFortressInfo::new),
                shared(SeedsShown.class, ExShowSeedMapInfo::new));
    }
}
