/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** The bars of a summon in the window of the party: a new one, or one that is there already. */
public record SExPartyPetWindow(boolean added, PartySummon summon) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(added ? 0x018 : 0x019);
        out.writeIntLE(summon.objectId());
        out.writeIntLE(summon.npcId());
        out.writeByte(summon.summonType());
        out.writeIntLE(summon.ownerId());
        out.writeIntLE(summon.hp());
        out.writeIntLE(summon.maxHp());
        out.writeIntLE(summon.mp());
        out.writeIntLE(summon.maxMp());
    }
}
