/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExReplyDominionInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowDominionRegistry;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowOwnthingPos;
import app.l2nx.highfive.territory.view.TerritoriesShown;
import app.l2nx.highfive.territory.view.TerritoryWarShown;
import app.l2nx.highfive.territory.view.TerritoryWardsShown;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class TerritoryMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(TerritoriesShown.class, ExReplyDominionInfo::new),
                shared(TerritoryWardsShown.class, ExShowOwnthingPos::new),
                shared(TerritoryWarShown.class, ExShowDominionRegistry::new));
    }
}
