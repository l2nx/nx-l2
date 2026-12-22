/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/**
 * @param response of the invited player: 1 accepted, 0 declined, -1 refuses all invitations
 * @param distribution number of the way the party shares loot, 0 when nobody has joined
 */
public record SJoinParty(int response, int distribution) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x3A);
        out.writeIntLE(response);
        out.writeIntLE(distribution);
        if (distribution != 0) {
            // Meaning unknown.
            out.writeIntLE(0);
            out.writeIntLE(0);
        }
    }
}
