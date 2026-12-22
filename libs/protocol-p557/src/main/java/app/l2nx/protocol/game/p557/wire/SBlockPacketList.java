/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;

public record SBlockPacketList(List<String> names) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD5);
        out.writeIntLE(names.size());
        for (String name : names) {
            Wire.writeString(out, name);
            // A memo, which the server does not keep.
            Wire.writeString(out, "");
        }
    }
}
