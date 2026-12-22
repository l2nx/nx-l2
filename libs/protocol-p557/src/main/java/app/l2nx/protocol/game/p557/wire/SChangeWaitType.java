/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** @param type 0 sits, 1 stands, 2 feigns death, 3 gets up after it */
@Builder(toBuilder = true)
public record SChangeWaitType(int objectId, int type, int x, int y, int z) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x29);
        out.writeIntLE(objectId);
        out.writeIntLE(type);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
    }
}
