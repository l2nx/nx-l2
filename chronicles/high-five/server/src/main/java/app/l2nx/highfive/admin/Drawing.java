/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.admin;

import app.l2nx.highfive.admin.view.DrawingShown;
import app.l2nx.highfive.admin.view.DrawingShown.Line;
import app.l2nx.highfive.admin.view.DrawingShown.Point;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;

/** A drawing in the making; the client keeps the old one of a name when the new one is empty. */
@RequiredArgsConstructor
public final class Drawing {
    private final String name;
    private final int x;
    private final int y;
    private final int z;
    private final List<Point> points = new ArrayList<>();
    private final List<Line> lines = new ArrayList<>();

    public void addPoint(String text, Color color, int atX, int atY, int atZ) {
        points.add(new Point(text, color.getRGB(), atX, atY, atZ));
    }

    public void addLine(Color color, int fromX, int fromY, int fromZ, int toX, int toY, int toZ) {
        lines.add(new Line(color.getRGB(), fromX, fromY, fromZ, toX, toY, toZ));
    }

    public DrawingShown shown() {
        return new DrawingShown(name, x, y, z, points, lines);
    }
}
