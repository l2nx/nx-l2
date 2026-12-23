/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** One party matching room. No real client confirms it. */
@Builder(toBuilder = true)
public record SPartyRoomInfo(int id, String title, int lootType, int minLevel, int maxLevel, int maxMembers, int region)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x9D);
        out.writeIntLE(id);
        out.writeIntLE(maxMembers);
        out.writeIntLE(minLevel);
        out.writeIntLE(maxLevel);
        out.writeIntLE(lootType);
        out.writeIntLE(region);
        Wire.writeString(out, title);
    }
}
