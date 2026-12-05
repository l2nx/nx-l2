/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;
import java.util.Arrays;
import java.util.Objects;

public record GameGuardReply(byte[] reply) implements GameClientPacket {
    public static final int REPLY_BYTES = 17;

    public GameGuardReply {
        Objects.requireNonNull(reply, "reply");
        if (reply.length != REPLY_BYTES) {
            throw new IllegalArgumentException("A reply has " + REPLY_BYTES + " bytes, not " + reply.length);
        }
        reply = reply.clone();
    }

    public static GameGuardReply decode(ByteBuf body) {
        return Bodies.parse("GameGuardReply", body, in -> {
            final byte[] reply = new byte[REPLY_BYTES];
            in.readBytes(reply);
            return new GameGuardReply(reply);
        });
    }

    @Override
    public void encode(ByteBuf out) {
        out.writeByte(GameClientOpcode.GAMEGUARD_REPLY.opcode());
        out.writeBytes(reply);
    }

    @Override
    public byte[] reply() {
        return reply.clone();
    }

    @Override
    public boolean equals(Object other) {
        return (other instanceof GameGuardReply that) && Arrays.equals(reply, that.reply);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(reply);
    }

    /** Never prints the anti-cheat's answer. */
    @Override
    public String toString() {
        return "GameGuardReply[]";
    }
}
