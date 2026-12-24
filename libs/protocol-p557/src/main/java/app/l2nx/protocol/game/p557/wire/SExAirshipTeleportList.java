/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** @param dockId the number under which the client knows the place of the dock */
public record SExAirshipTeleportList(int dockId, List<Destination> destinations) implements WirePacket {
    public SExAirshipTeleportList {
        destinations = List.copyOf(destinations);
    }

    /** @param number what the client answers with */
    @Builder(toBuilder = true)
    public record Destination(int number, int fuel, int x, int y, int z) {
        private void write(ByteBuf out) {
            out.writeIntLE(number);
            out.writeIntLE(fuel);
            out.writeIntLE(x);
            out.writeIntLE(y);
            out.writeIntLE(z);
        }
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x09B);
        out.writeIntLE(dockId);
        out.writeIntLE(destinations.size());
        destinations.forEach(destination -> destination.write(out));
    }
}
