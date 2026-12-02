/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** The 14 bytes after the slot carry nothing the server reads. */
public record CharacterSelect(int slot) implements GameClientPacket {
    private static final int TRAILER = 2 + (3 * 4);

    public static CharacterSelect decode(ByteBuf body) {
        return Bodies.parse("CharacterSelect", body, in -> new CharacterSelect(in.readIntLE()));
    }

    @Override
    public void encode(ByteBuf out) {
        out.writeByte(GameClientOpcode.CHARACTER_SELECT.opcode());
        out.writeIntLE(slot);
        out.writeZero(TRAILER);
    }
}
