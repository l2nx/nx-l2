/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;

public record SExServerPrimitive(String name, int x, int y, int z, List<Point> points, List<Line> lines)
        implements WirePacket {
    private static final int RANGE = 65_535;

    public SExServerPrimitive {
        points = List.copyOf(points);
        lines = List.copyOf(lines);
    }

    /** @param text in the color of the point, {@code null} for none */
    public record Point(String text, int color, int x, int y, int z) {}

    public record Line(int color, int fromX, int fromY, int fromZ, int toX, int toY, int toZ) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x011);
        Wire.writeString(out, name);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
        out.writeIntLE(RANGE);
        out.writeIntLE(RANGE);
        out.writeIntLE(points.size() + lines.size());
        for (Point point : points) {
            out.writeByte(1);
            Wire.writeString(out, point.text());
            writeColor(out, point.color());
            out.writeIntLE(point.text() == null ? 0 : 1);
            out.writeIntLE(point.x());
            out.writeIntLE(point.y());
            out.writeIntLE(point.z());
        }
        for (Line line : lines) {
            out.writeByte(2);
            Wire.writeString(out, null);
            writeColor(out, line.color());
            out.writeIntLE(0);
            out.writeIntLE(line.fromX());
            out.writeIntLE(line.fromY());
            out.writeIntLE(line.fromZ());
            out.writeIntLE(line.toX());
            out.writeIntLE(line.toY());
            out.writeIntLE(line.toZ());
        }
    }

    private static void writeColor(ByteBuf out, int color) {
        out.writeIntLE((color >> 16) & 0xFF);
        out.writeIntLE((color >> 8) & 0xFF);
        out.writeIntLE(color & 0xFF);
    }
}
