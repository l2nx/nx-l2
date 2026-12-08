/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.CodeTable;

public enum GameClientOpcode {
    LOGOUT(0x00),
    PROTOCOL_VERSION(0x0E),
    ENTER_WORLD(0x11),
    CHARACTER_SELECT(0x12),
    AUTH_LOGIN(0x2B),
    APPEARING(0x3A),
    TARGET_UNSELECTED(0x48),
    VALIDATE_POSITION(0x59),
    PLEDGE_INFO(0x65),
    PLEDGE_CREST(0x67),
    REQUEST_RESTART_POINT(0x7D),
    REQUEST_SKILL_COOL_TIME(0xA6),
    NET_PING(0xB1),
    GAMEGUARD_REPLY(0xCB);

    private static final CodeTable<GameClientOpcode> BY_OPCODE = new CodeTable<>(values(), GameClientOpcode::opcode);

    private final int opcode;

    GameClientOpcode(int opcode) {
        this.opcode = opcode;
    }

    public int opcode() {
        return opcode;
    }

    /**
     * @return {@code null} when the opcode has no record
     */
    public static GameClientOpcode of(int opcode) {
        return BY_OPCODE.of(opcode);
    }
}
