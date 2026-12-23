/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

/**
 * Invites a player into the party.
 *
 * @param name chooses the player. The client writes the object id of that player at the end; the id is not read as a choice.
 * @param distribution number of the way to share loot, for a party that does not exist yet
 */
public record CJoinParty(String name, int distribution) implements WirePacket {
    public static final int OPCODE = 0x42;

    public static CJoinParty decode(ByteBuf body) {
        return Bodies.parse("CJoinParty", body, in -> new CJoinParty(Wire.readString(in), in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        Wire.writeString(out, name);
        out.writeIntLE(distribution);
    }
}
