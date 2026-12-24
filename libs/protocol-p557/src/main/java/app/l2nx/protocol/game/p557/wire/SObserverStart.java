/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

public record SObserverStart(int x, int y, int z) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xEB);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
        out.writeByte(0);
        out.writeByte(0xC0);
        out.writeByte(0);
    }
}
