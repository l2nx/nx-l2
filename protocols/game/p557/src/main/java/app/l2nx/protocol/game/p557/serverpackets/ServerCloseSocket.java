/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import io.netty.buffer.ByteBuf;

public record ServerCloseSocket() implements GameServerPacket {
    public static final ServerCloseSocket INSTANCE = new ServerCloseSocket();

    public static ServerCloseSocket read(ByteBuf body) {
        return INSTANCE;
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(GameServerOpcode.SERVER_CLOSE_SOCKET.opcode());
    }
}
