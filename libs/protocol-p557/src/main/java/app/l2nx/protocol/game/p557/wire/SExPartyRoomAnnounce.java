/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** A party room is announced to the whole server. What the client calls each field is known, no real one confirms it. */
@Builder(toBuilder = true)
public record SExPartyRoomAnnounce(
        String ownerName, String title, int serverId, int roomId, int minLevel, int maxLevel, int memberCount)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x3BE);
        Wire.writeSizedString(out, ownerName);
        Wire.writeSizedString(out, title);
        // The world and its master server.
        out.writeIntLE(serverId);
        out.writeIntLE(serverId);
        out.writeIntLE(roomId);
        out.writeIntLE(minLevel);
        out.writeIntLE(maxLevel);
        out.writeIntLE(memberCount);
        // The rank of the owner, the castle of its clan and an emblem of an event, all shown before the name.
        out.writeZero(3);
        // The background of the line.
        out.writeIntLE(0);
    }
}
