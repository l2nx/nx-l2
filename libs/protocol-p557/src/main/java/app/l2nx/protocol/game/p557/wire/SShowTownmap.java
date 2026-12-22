/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record SShowTownmap(String texture, int x, int y) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xEA);
        Wire.writeString(out, texture);
        out.writeIntLE(x);
        out.writeIntLE(y);
    }
}
