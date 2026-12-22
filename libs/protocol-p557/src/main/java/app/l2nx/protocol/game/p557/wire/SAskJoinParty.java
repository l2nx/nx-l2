/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

/**
 * Another player invites into a party.
 *
 * @param distribution number of the way the party shares loot
 */
public record SAskJoinParty(String inviterName, int distribution) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x39);
        Wire.writeString(out, inviterName);
        out.writeIntLE(distribution);
    }
}
