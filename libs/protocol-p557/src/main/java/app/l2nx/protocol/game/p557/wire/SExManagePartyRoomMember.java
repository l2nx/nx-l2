/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/**
 * One member of the room. No real client confirms it.
 *
 * @param change 0 has come, 1 has changed, 2 has left
 */
public record SExManagePartyRoomMember(int change, RoomMember member) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x0A);
        out.writeIntLE(change);
        member.write(out);
    }
}
