/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.admin.view.DrawingShown;
import app.l2nx.highfive.admin.view.ZoneBordersShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.ZoneDrawings;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExServerPrimitive;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class AdminMappers implements P267Table {
    private static final int SIZE_HINT = 1_024;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(DrawingShown.class, ExServerPrimitive::new).sizeHint(SIZE_HINT),
                shared(
                                ZoneBordersShown.class,
                                event -> ZoneDrawings.of(event).stream()
                                        .map(ExServerPrimitive::new)
                                        .toList())
                        .sizeHint(SIZE_HINT));
    }
}
