/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import io.netty.buffer.ByteBuf;

/** The answer to a granted logout; the server closes the connection after it. */
public record LogOutOk() implements GameServerPacket {
    public static final LogOutOk INSTANCE = new LogOutOk();

    public static LogOutOk read(ByteBuf body) {
        return INSTANCE;
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(GameServerOpcode.LOG_OUT_OK.opcode());
    }
}
