/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record SSnoop(int snoopedId, String snoopedName, int channel, String speaker, String text)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xDB);
        out.writeIntLE(snoopedId);
        Wire.writeString(out, snoopedName);
        out.writeIntLE(0);
        out.writeIntLE(channel);
        Wire.writeString(out, speaker);
        Wire.writeString(out, text);
    }
}
