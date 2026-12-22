/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

/** A friend has entered the world or left it. */
public record SFriendStatus(boolean online, String name, int objectId) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x59);
        out.writeIntLE(online ? 1 : 0);
        Wire.writeString(out, name);
        if (!online) {
            out.writeIntLE(objectId);
        }
    }
}
