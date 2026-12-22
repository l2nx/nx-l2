/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public record SFriendRemove(String name) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x57);
        // The result: the friend is gone from the list.
        out.writeIntLE(1);
        Wire.writeString(out, name);
    }
}
