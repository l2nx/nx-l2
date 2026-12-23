/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.LegacyPacket;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.movement.view.MovementStarted;
import app.l2nx.highfive.movement.view.MovementStopped;
import java.util.ArrayList;
import java.util.List;

/** Walks as it is told, at the speed of the server, and does nothing by itself. */
final class WalkingClient implements ClientPort {
    private static final int SPEED = 120;
    private static final int TICK_MILLIS = 100;

    double x = 1_000;
    double y = 1_040;
    double goalX = x;
    double goalY = y;
    final List<String> heard = new ArrayList<>();

    @Override
    public void emit(ViewEvent event) {
        switch (event) {
            case MovementStarted started -> {
                x = started.place().x();
                y = started.place().y();
                switch (started.destination()) {
                    case Destination.Point point -> {
                        goalX = point.x();
                        goalY = point.y();
                    }
                    case Destination.Target target -> {
                        final double left = Math.hypot(
                                target.place().x() - x, target.place().y() - y);
                        final double part = left == 0 ? 0 : Math.max(0, left - target.distance()) / left;
                        goalX = x + ((target.place().x() - x) * part);
                        goalY = y + ((target.place().y() - y) * part);
                    }
                }
                heard.add("go to %.0f %.0f".formatted(goalX, goalY));
            }
            case MovementStopped stopped -> {
                x = stopped.place().x();
                y = stopped.place().y();
                goalX = x;
                goalY = y;
                heard.add("stand at %.0f %.0f".formatted(x, y));
            }
            default -> heard.add(event.getClass().getSimpleName());
        }
    }

    @Override
    public void emitAndClose(ViewEvent event) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void legacy(LegacyPacket packet) {}

    @Override
    public void legacyAndClose(LegacyPacket packet) {
        throw new UnsupportedOperationException();
    }

    void walks() {
        final double left = Math.hypot(goalX - x, goalY - y);
        final double step = SPEED * TICK_MILLIS / 1_000.0;
        final double part = left <= step ? 1 : step / left;
        x += (goalX - x) * part;
        y += (goalY - y) * part;
    }
}
