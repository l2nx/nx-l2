/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.CodeTable;
import io.netty.buffer.ByteBuf;

public enum GameServerExOpcode {
    EX_AUTO_SOUL_SHOT(0x0C),
    EX_USER_BOOKMARK(0x85),
    EX_USER_INFO_INVEN_WEIGHT(0x169),
    EX_CHAR_INFO(0x257),
    EX_ITEM_SCORE(0x390);

    public static final int PREFIX = 0xFE;

    private static final CodeTable<GameServerExOpcode> BY_OPCODE =
            new CodeTable<>(values(), GameServerExOpcode::opcode);

    private final int opcode;

    GameServerExOpcode(int opcode) {
        this.opcode = opcode;
    }

    public int opcode() {
        return opcode;
    }

    /**
     * @return {@code null} when the opcode has no record
     */
    public static GameServerExOpcode of(int opcode) {
        return BY_OPCODE.of(opcode);
    }

    public void write(ByteBuf out) {
        out.writeByte(PREFIX);
        out.writeShortLE(opcode);
    }
}
