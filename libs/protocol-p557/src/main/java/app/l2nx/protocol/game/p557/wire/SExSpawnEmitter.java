/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** A soul flies from the NPC to the player. */
public record SExSpawnEmitter(int npcObjectId, int playerObjectId) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x05E);
        out.writeIntLE(npcObjectId);
        out.writeIntLE(playerObjectId);
        out.writeIntLE(0);
    }
}
