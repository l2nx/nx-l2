/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

/** A new friend, without their level: the client asks for the list to show it. */
public record SL2FriendAdd(int objectId, String name, boolean online) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x76);
        out.writeIntLE(1);
        out.writeIntLE(objectId);
        Wire.writeString(out, name);
        out.writeIntLE(online ? 1 : 0);
        out.writeIntLE(online ? objectId : 0);
    }
}
