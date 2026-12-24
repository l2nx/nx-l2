/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.henna.view.DrawnHennasShown;
import app.l2nx.highfive.henna.view.HennaOffersShown;
import app.l2nx.highfive.henna.view.HennaPreviewShown;
import app.l2nx.highfive.henna.view.HennasInspected;
import app.l2nx.highfive.henna.view.HennasShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.GMHennaInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.HennaEquipList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.HennaInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.HennaPreview;
import app.l2nx.highfive.network.protocol.p267.serverpackets.HennaRemoveList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class HennaMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(HennasInspected.class, GMHennaInfo::new),
                shared(HennasShown.class, HennaInfo::new),
                shared(HennaOffersShown.class, HennaEquipList::new),
                shared(HennaPreviewShown.class, HennaPreview::new),
                shared(DrawnHennasShown.class, HennaRemoveList::new));
    }
}
