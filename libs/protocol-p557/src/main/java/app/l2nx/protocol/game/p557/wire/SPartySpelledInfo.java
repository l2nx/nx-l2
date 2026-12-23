/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;

/**
 * The icons next to the bars of a member or a summon.
 *
 * @param kind 0 a player, 1 a pet, 2 a servitor
 */
public record SPartySpelledInfo(int kind, int objectId, List<AbnormalIcon> icons) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xF4);
        out.writeIntLE(kind);
        out.writeIntLE(objectId);
        out.writeIntLE(icons.size());
        icons.forEach(icon -> icon.write(out));
    }
}
