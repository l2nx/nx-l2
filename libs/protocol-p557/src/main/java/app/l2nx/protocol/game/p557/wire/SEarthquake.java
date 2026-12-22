/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record SEarthquake(int x, int y, int z, int intensity, int seconds) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD3);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
        out.writeIntLE(intensity);
        out.writeIntLE(seconds);
        out.writeZero(4);
    }
}
