/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.admin.view.ZoneBordersShown;
import app.l2nx.highfive.admin.view.ZoneBordersShown.Edge;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExServerPrimitive;
import java.awt.Color;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

@Component
final class AdminMappers implements P267Table {
    /** A packet holds about 1,500 lines, and in some places of the datapack the zones have almost 2,000 together. */
    private static final int DRAWINGS = 4;

    private static final int FAR_BELOW = -16_000;
    private static final int SIZE_HINT = 1_024;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(shared(ZoneBordersShown.class, AdminMappers::drawings).sizeHint(SIZE_HINT));
    }

    /** Always all of them, since a drawing stays until another of its name comes. */
    private static List<ExServerPrimitive> drawings(ZoneBordersShown event) {
        return IntStream.range(0, DRAWINGS)
                .mapToObj(number -> drawing(event, number))
                .toList();
    }

    private static ExServerPrimitive drawing(ZoneBordersShown event, int number) {
        final ExServerPrimitive drawing = new ExServerPrimitive("Zones" + number, event.x(), event.y(), FAR_BELOW);
        // The client keeps the old drawing when the new one is empty.
        drawing.addLine(Color.BLACK, event.x(), event.y(), FAR_BELOW, event.x(), event.y(), FAR_BELOW);
        for (int i = number; i < event.edges().size(); i += DRAWINGS) {
            final Edge edge = event.edges().get(i);
            drawing.addLine(Color.GREEN, edge.fromX(), edge.fromY(), event.z(), edge.toX(), edge.toY(), event.z());
        }
        return drawing;
    }
}
