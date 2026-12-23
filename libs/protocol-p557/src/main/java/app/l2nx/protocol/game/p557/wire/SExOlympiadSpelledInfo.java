/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;

/** The layout is that of a reference server, no client has confirmed it. */
public record SExOlympiadSpelledInfo(int objectId, List<AbnormalIcon> icons) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x07C);
        out.writeIntLE(objectId);
        out.writeIntLE(icons.size());
        icons.forEach(icon -> icon.write(out));
    }
}
