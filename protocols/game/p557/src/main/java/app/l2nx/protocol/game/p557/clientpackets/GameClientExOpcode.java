/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.CodeTable;
import io.netty.buffer.ByteBuf;

public enum GameClientExOpcode {
    EX_REQ_MANOR_LIST(0x01),
    EX_AUTO_SOULSHOT(0x0D),
    EX_LOAD_UI_SETTING(0x21),
    EX_USER_BOOKMARK(0x4E),
    EX_POST_ITEM_FEE(0x6D),
    EX_USER_HARDWARE_INFO(0xB1),
    EX_SELECTED_QUEST_ZONEID(0x101),
    EX_BR_VIP_PRODUCT_LIST_REQ(0x10C),
    EX_REQUEST_LUCKY_GAME_INFO(0x10D),
    EX_USER_BAN_INFO(0x160),
    EX_REQUEST_CLASS_CHANGE_VERIFYING(0x168),
    EX_AUTO_PLAY_SETTING(0x179),
    EX_BR_VERSION(0x24D),
    EX_TELEPORT_UI(0x259),
    EX_ADENLAB_BOSS_INFO(0x2A4),
    EX_ADENLAB_TRANSCEND_PROB(0x2AC),
    EX_CRAFT_SLOT_PROB_LIST(0x2B1),
    EX_UNNAMED_2F5(0x2F5),
    EX_UNNAMED_312(0x312),
    EX_UNNAMED_319(0x319),
    EX_UNNAMED_329(0x329),
    EX_UNNAMED_32D(0x32D),
    EX_UNNAMED_32F(0x32F),
    EX_UNNAMED_331(0x331),
    EX_UNNAMED_333(0x333),
    EX_UNNAMED_335(0x335),
    EX_UNNAMED_337(0x337),
    EX_UNNAMED_348(0x348);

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
