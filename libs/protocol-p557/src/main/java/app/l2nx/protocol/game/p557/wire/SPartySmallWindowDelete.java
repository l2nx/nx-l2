/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public record SPartySmallWindowDelete(int objectId, String name) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x51);
        out.writeIntLE(objectId);
        Wire.writeString(out, name);
    }
}
