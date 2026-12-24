/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record SRide(int objectId, boolean mounted, int mountType, int mountNpcId, int x, int y, int z)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x8C);
        out.writeIntLE(objectId);
        out.writeIntLE(mounted ? 1 : 0);
        out.writeIntLE(mountType);
        out.writeIntLE(mountNpcId);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
    }
}
