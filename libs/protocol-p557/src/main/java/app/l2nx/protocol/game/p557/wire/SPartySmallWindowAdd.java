/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

public record SPartySmallWindowAdd(int leaderId, int distribution, PartyMember member) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x4F);
        out.writeIntLE(leaderId);
        out.writeIntLE(distribution);
        member.write(out, 0);
    }
}
