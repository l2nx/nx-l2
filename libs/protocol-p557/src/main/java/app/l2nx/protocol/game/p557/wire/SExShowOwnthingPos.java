/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;

/** Where the wards of the territories are. */
public record SExShowOwnthingPos(List<Thing> things) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x094);
        out.writeIntLE(things.size());
        for (Thing thing : things) {
            out.writeIntLE(thing.id());
            out.writeIntLE(thing.x());
            out.writeIntLE(thing.y());
            out.writeIntLE(thing.z());
        }
    }

    public record Thing(int id, int x, int y, int z) {}
}
