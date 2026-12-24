/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.admin.Drawing;
import app.l2nx.highfive.admin.view.DrawingShown;
import app.l2nx.highfive.admin.view.ZoneBordersShown;
import app.l2nx.highfive.admin.view.ZoneBordersShown.Edge;
import java.awt.Color;
import java.util.List;
import java.util.stream.IntStream;

public final class ZoneDrawings {
    /** A packet holds about 1,500 lines, and in some places of the datapack the zones have almost 2,000 together. */
    private static final int DRAWINGS = 4;

    private static final int FAR_BELOW = -16_000;

    private ZoneDrawings() {}

    /** Always all of them, since a drawing stays until another of its name comes. */
    public static List<DrawingShown> of(ZoneBordersShown event) {
        return IntStream.range(0, DRAWINGS)
                .mapToObj(number -> drawing(event, number))
                .toList();
    }

    private static DrawingShown drawing(ZoneBordersShown event, int number) {
        final Drawing drawing = new Drawing("Zones" + number, event.x(), event.y(), FAR_BELOW);
        // The client keeps the old drawing when the new one is empty.
        drawing.addLine(Color.BLACK, event.x(), event.y(), FAR_BELOW, event.x(), event.y(), FAR_BELOW);
        for (int i = number; i < event.edges().size(); i += DRAWINGS) {
            final Edge edge = event.edges().get(i);
            drawing.addLine(Color.GREEN, edge.fromX(), edge.fromY(), event.z(), edge.toX(), edge.toY(), event.z());
        }
        return drawing.shown();
    }
}
