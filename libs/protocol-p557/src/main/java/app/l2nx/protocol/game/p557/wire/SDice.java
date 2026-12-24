/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** @param x where the dice falls, as {@code y} and {@code z} */
@Builder(toBuilder = true)
public record SDice(int objectId, int itemId, int number, int x, int y, int z) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xDA);
        out.writeIntLE(objectId);
        out.writeIntLE(itemId);
        out.writeIntLE(number);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
    }
}
