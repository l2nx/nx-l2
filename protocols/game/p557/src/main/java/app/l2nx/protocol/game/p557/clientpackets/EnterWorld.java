/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import io.netty.buffer.ByteBuf;

public record EnterWorld() implements GameClientPacket {
    public static final EnterWorld INSTANCE = new EnterWorld();

    public static EnterWorld decode(ByteBuf body) {
        return INSTANCE;
    }

    @Override
    public void encode(ByteBuf out) {
        out.writeByte(GameClientOpcode.ENTER_WORLD.opcode());
    }
}
