/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

public record SPledgeStatusChanged(int serverId, int leaderId, int clanId, int crestId, int allyId, int allyCrestId)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xCD);
        out.writeIntLE(serverId);
        out.writeIntLE(leaderId);
        out.writeIntLE(clanId);
        out.writeIntLE(crestId);
        out.writeIntLE(allyId);
        out.writeIntLE(allyCrestId);
        out.writeIntLE(0);
        out.writeIntLE(0);
    }
}
