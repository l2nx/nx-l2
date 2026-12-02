/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.CodeTable;

/** Server opcodes that have a record. */
public enum GameServerOpcode {
    DIE(0x00),
    REVIVE(0x01),
    CHARACTER_SELECTION_INFO(0x09),
    CHARACTER_SELECTED(0x0B),
    STATUS_UPDATE(0x18),
    SERVER_CLOSE(0x20),
    TELEPORT_TO_LOCATION(0x22),
    VERSION_CHECK(0x2E),
    USER_INFO(0x32),
    LOG_OUT_OK(0x84),
    PLEDGE_INFO(0x89),
    SERVER_CLOSE_SOCKET(0xB0),
    NET_PING(0xD9);

    private static final CodeTable<GameServerOpcode> BY_OPCODE = new CodeTable<>(values(), GameServerOpcode::opcode);

    private final int opcode;

    GameServerOpcode(int opcode) {
        this.opcode = opcode;
    }

    public int opcode() {
        return opcode;
    }

    /**
     * @return {@code null} when the opcode has no record
     */
    public static GameServerOpcode of(int opcode) {
        return BY_OPCODE.of(opcode);
    }
}
