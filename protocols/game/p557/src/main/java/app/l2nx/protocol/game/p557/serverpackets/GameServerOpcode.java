/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.CodeTable;

public enum GameServerOpcode {
    DIE(0x00),
    REVIVE(0x01),
    CHARACTER_SELECTION_INFO(0x09),
    CHARACTER_SELECTED(0x0B),
    NPC_INFO(0x0C),
    ITEM_LIST(0x11),
    STATUS_UPDATE(0x18),
    ACTION_FAIL(0x1F),
    SERVER_CLOSE(0x20),
    INVENTORY_UPDATE(0x21),
    TELEPORT_TO_LOCATION(0x22),
    VERSION_CHECK(0x2E),
    MOVE_TO_LOCATION(0x2F),
    USER_INFO(0x32),
    ATTACK(0x33),
    STOP_MOVE(0x47),
    MAGIC_SKILL_USE(0x48),
    MAGIC_SKILL_CANCELED(0x49),
    MAGIC_SKILL_LAUNCHED(0x54),
    SYSTEM_MESSAGE(0x62),
    VALIDATE_LOCATION(0x79),
    LOG_OUT_OK(0x84),
    ABNORMAL_STATUS_UPDATE(0x85),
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
