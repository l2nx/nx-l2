/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

public record SSocialAction(int objectId, int actionId) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x27);
        out.writeIntLE(objectId);
        out.writeIntLE(actionId);
        out.writeZero(4);
    }
}
