/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

public record SPledgeShowInfoUpdate(int clanId, int serverId, PledgeState state) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x8E);
        out.writeIntLE(clanId);
        out.writeIntLE(serverId);
        state.write(out);
        out.writeIntLE(0);
    }
}
