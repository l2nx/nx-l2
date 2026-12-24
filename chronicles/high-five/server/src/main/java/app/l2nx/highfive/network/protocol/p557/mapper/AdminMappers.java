/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.admin.view.DrawingShown;
import app.l2nx.highfive.admin.view.PacketForged;
import app.l2nx.highfive.admin.view.ZoneBordersShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.ZoneDrawings;
import app.l2nx.highfive.network.protocol.p557.P557Adapter;
import app.l2nx.protocol.game.p557.wire.SExServerPrimitive;
import app.l2nx.protocol.game.p557.wire.SExServerPrimitive.Line;
import app.l2nx.protocol.game.p557.wire.SExServerPrimitive.Point;
import app.l2nx.protocol.game.p557.wire.WirePacket;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class AdminMappers implements P557Table {
    private static final int SIZE_HINT = 1_024;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(PacketForged.class, AdminMappers::forged),
                shared(DrawingShown.class, AdminMappers::drawing).sizeHint(SIZE_HINT),
                shared(
                                ZoneBordersShown.class,
                                event -> ZoneDrawings.of(event).stream()
                                        .map(AdminMappers::drawing)
                                        .toList())
                        .sizeHint(SIZE_HINT));
    }

    private static SExServerPrimitive drawing(DrawingShown event) {
        return new SExServerPrimitive(
                event.name(),
                event.x(),
                event.y(),
                event.z(),
                event.points().stream()
                        .map(point -> new Point(point.text(), point.color(), point.x(), point.y(), point.z()))
                        .toList(),
                event.lines().stream()
                        .map(line -> new Line(
                                line.color(),
                                line.fromX(),
                                line.fromY(),
                                line.fromZ(),
                                line.toX(),
                                line.toY(),
                                line.toZ()))
                        .toList());
    }

    /** Another protocol gives the same bytes another meaning. */
    private static Object forged(PacketForged event) {
        final WirePacket packet = out -> out.writeBytes(event.body());
        return event.protocol().equals(P557Adapter.ID) ? packet : List.of();
    }
}
