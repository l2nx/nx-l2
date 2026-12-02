/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** The server's ping; the client echoes the token. */
public record NetPing(int token) implements GameServerPacket {
    public static NetPing read(ByteBuf body) {
        return Bodies.parse("NetPing", body, in -> new NetPing(in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(GameServerOpcode.NET_PING.opcode());
        out.writeIntLE(token);
    }
}
