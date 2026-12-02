/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import io.netty.buffer.ByteBuf;

public record Logout() implements GameClientPacket {
    public static final Logout INSTANCE = new Logout();

    public static Logout decode(ByteBuf body) {
        return INSTANCE;
    }

    @Override
    public void encode(ByteBuf out) {
        out.writeByte(GameClientOpcode.LOGOUT.opcode());
    }
}
