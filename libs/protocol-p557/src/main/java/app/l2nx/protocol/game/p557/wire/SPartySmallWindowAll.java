/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;

/** The whole window of the party, without the player who gets it. */
public record SPartySmallWindowAll(int leaderId, int distribution, List<PartyMember> others) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x4E);
        out.writeIntLE(leaderId);
        out.writeByte(distribution);
        out.writeByte(others.size());
        for (PartyMember member : others) {
            member.write(out, 1);
            final PartySummon summon = member.summon();
            out.writeIntLE(summon == null ? 0 : 1);
            if (summon != null) {
                out.writeIntLE(summon.objectId());
                out.writeIntLE(summon.npcId());
                out.writeByte(summon.summonType());
                Wire.writeString(out, summon.name());
                out.writeIntLE(summon.hp());
                out.writeIntLE(summon.maxHp());
                out.writeIntLE(summon.mp());
                out.writeIntLE(summon.maxMp());
                out.writeByte(summon.level());
            }
        }
    }
}
