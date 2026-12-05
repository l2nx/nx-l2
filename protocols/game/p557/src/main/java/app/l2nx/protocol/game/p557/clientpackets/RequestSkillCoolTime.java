/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import io.netty.buffer.ByteBuf;

public record RequestSkillCoolTime() implements GameClientPacket {
    public static final RequestSkillCoolTime INSTANCE = new RequestSkillCoolTime();

    public static RequestSkillCoolTime decode(ByteBuf body) {
        return INSTANCE;
    }

    @Override
    public void encode(ByteBuf out) {
        out.writeByte(GameClientOpcode.REQUEST_SKILL_COOL_TIME.opcode());
    }
}
