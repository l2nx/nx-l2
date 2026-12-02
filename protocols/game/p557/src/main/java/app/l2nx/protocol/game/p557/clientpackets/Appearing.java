/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import io.netty.buffer.ByteBuf;

/** The server finishes a teleport, a revival at a restart point included, only after this answer. */
public record Appearing() implements GameClientPacket {
    public static final Appearing INSTANCE = new Appearing();

    public static Appearing decode(ByteBuf body) {
        return INSTANCE;
    }

    @Override
    public void encode(ByteBuf out) {
        out.writeByte(GameClientOpcode.APPEARING.opcode());
    }
}
