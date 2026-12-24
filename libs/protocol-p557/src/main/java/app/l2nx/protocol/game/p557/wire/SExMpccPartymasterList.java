/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;

/** Who leads the parties of the channel. */
public record SExMpccPartymasterList(List<String> names) implements WirePacket {
    public SExMpccPartymasterList {
        names = List.copyOf(names);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0xA3);
        out.writeIntLE(names.size());
        names.forEach(name -> Wire.writeString(out, name));
    }
}
