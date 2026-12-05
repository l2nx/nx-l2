/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import io.netty.buffer.ByteBuf;

public record ExUnnamed348() implements GameClientPacket {
    public static final ExUnnamed348 INSTANCE = new ExUnnamed348();

    public static ExUnnamed348 decode(ByteBuf body) {
        return INSTANCE;
    }

    @Override
    public void encode(ByteBuf out) {
        GameClientExOpcode.EX_UNNAMED_348.write(out);
    }
}
