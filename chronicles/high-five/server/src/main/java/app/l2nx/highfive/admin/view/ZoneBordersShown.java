/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.admin.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/**
 * The borders of zones are drawn for a game master, in place of those drawn before.
 * @param x where the viewer stands
 * @param z the height the lines are drawn at
 * @param edges none: what was drawn goes
 */
public record ZoneBordersShown(int x, int y, int z, List<Edge> edges) implements ViewEvent {
    public record Edge(int fromX, int fromY, int toX, int toY) {}
}
