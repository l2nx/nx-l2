/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import io.netty.buffer.ByteBuf;

public record ExUnnamed32D() implements GameClientPacket {
    public static final ExUnnamed32D INSTANCE = new ExUnnamed32D();

    public static ExUnnamed32D decode(ByteBuf body) {
        return INSTANCE;
    }

    @Override
    public void encode(ByteBuf out) {
        GameClientExOpcode.EX_UNNAMED_32D.write(out);
    }
}
