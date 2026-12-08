/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** The cast of a creature ended before its hit time: interrupted, or cancelled by its player. */
public record MagicSkillCanceled(int objectId) implements GameServerPacket {
    public static MagicSkillCanceled read(ByteBuf body) {
        return Bodies.parse("MagicSkillCanceled", body, in -> new MagicSkillCanceled(in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(GameServerOpcode.MAGIC_SKILL_CANCELED.opcode());
        out.writeIntLE(objectId);
    }
}
