/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

public record SManagePledgePower(int clanId, int action, int privileges) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x2A);
        out.writeIntLE(clanId);
        out.writeIntLE(action);
        out.writeIntLE(privileges);
    }
}
