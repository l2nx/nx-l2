/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.admin.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/**
 * Points and lines are drawn in the world for a game master, in place of a drawing of the same name.
 *
 * @param x of the place the drawing belongs to
 */
public record DrawingShown(String name, int x, int y, int z, List<Point> points, List<Line> lines)
        implements ViewEvent {
    public DrawingShown {
        points = List.copyOf(points);
        lines = List.copyOf(lines);
    }

    /**
     * @param color {@code 0xRRGGBB}, higher bits do not count
     * @param text {@code null} for none; in the color of the point
     */
    public record Point(String text, int color, int x, int y, int z) {}

    /** @param color {@code 0xRRGGBB}, higher bits do not count */
    public record Line(int color, int fromX, int fromY, int fromZ, int toX, int toY, int toZ) {}
}
