/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.wire;

import io.netty.buffer.ByteBuf;

/** @param change 0 has come, 1 has changed, 2 has left */
public record SExManageMpccRoomMember(int change, MpccRoomMember member) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x9E);
        out.writeIntLE(change);
        member.write(out);
    }
}
