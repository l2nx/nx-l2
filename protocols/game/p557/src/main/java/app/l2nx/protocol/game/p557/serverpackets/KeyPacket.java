/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.Bodies;
import app.l2nx.protocol.game.p557.GameXorKeys;
import io.netty.buffer.ByteBuf;
import java.util.Arrays;
import java.util.Objects;
import lombok.Builder;

/**
 * Sent in clear. Only the first half of the XOR key travels; both sides append the same fixed tail. A refused protocol
 * version gets the result byte alone: {@link #REFUSED}.
 *
 * @param key the {@link GameXorKeys#SENT_BYTES} key bytes that travel; {@code null} in the refusal
 * @param encrypted whether the client turns its XOR on
 */
@Builder(toBuilder = true)
public record KeyPacket(byte[] key, boolean encrypted, int serverId) implements GameServerPacket {
    public static final KeyPacket REFUSED = builder().build();

    public KeyPacket {
        if (key != null) {
            if (key.length != GameXorKeys.SENT_BYTES) {
                throw new IllegalArgumentException(
                        "The key packet carries " + GameXorKeys.SENT_BYTES + " key bytes, not " + key.length);
            }
            key = key.clone();
        }
    }

    public static KeyPacket read(ByteBuf body) {
        return Bodies.parse("KeyPacket", body, in -> {
            if (in.readByte() == 0) {
                return REFUSED;
            }
            final byte[] key = new byte[GameXorKeys.SENT_BYTES];
            in.readBytes(key);
            return builder()
                    .key(key)
                    .encrypted(in.readIntLE() != 0)
                    .serverId(in.readIntLE())
                    .build();
        });
    }

    public boolean accepted() {
        return key != null;
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(GameServerOpcode.VERSION_CHECK.opcode());
        if (key == null) {
            out.writeByte(0);
            return;
        }
        out.writeByte(1);
        out.writeBytes(key);
        out.writeIntLE(encrypted ? 1 : 0);
        out.writeIntLE(serverId);
        // A tail the client does not read.
        out.writeByte(1);
        out.writeIntLE(0);
        out.writeZero(3);
    }

    @Override
    public byte[] key() {
        return key == null ? null : key.clone();
    }

    @Override
    public boolean equals(Object other) {
        return (other instanceof KeyPacket that)
                && Arrays.equals(key, that.key)
                && (encrypted == that.encrypted)
                && (serverId == that.serverId);
    }

    @Override
    public int hashCode() {
        return (31 * Objects.hash(encrypted, serverId)) + Arrays.hashCode(key);
    }

    /** Never prints the key. */
    @Override
    public String toString() {
        return "KeyPacket[accepted=" + accepted() + ", encrypted=" + encrypted + ", serverId=" + serverId + "]";
    }
}
