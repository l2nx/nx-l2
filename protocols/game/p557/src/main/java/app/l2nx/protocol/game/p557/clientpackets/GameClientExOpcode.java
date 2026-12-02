/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.CodeTable;
import io.netty.buffer.ByteBuf;

/** Extended client opcodes: the {@link #PREFIX} byte, then the opcode as a little-endian short. */
public enum GameClientExOpcode {
    EX_AUTO_PLAY_SETTING(0x179);

    public static final int PREFIX = 0xD0;

    private static final CodeTable<GameClientExOpcode> BY_OPCODE =
            new CodeTable<>(values(), GameClientExOpcode::opcode);

    private final int opcode;

    GameClientExOpcode(int opcode) {
        this.opcode = opcode;
    }

    public int opcode() {
        return opcode;
    }

    /**
     * @return {@code null} when the opcode has no record
     */
    public static GameClientExOpcode of(int opcode) {
        return BY_OPCODE.of(opcode);
    }

    public void write(ByteBuf out) {
        out.writeByte(PREFIX);
        out.writeShortLE(opcode);
    }
}
