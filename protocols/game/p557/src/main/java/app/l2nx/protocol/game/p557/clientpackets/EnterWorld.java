/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;
import java.util.Arrays;
import java.util.Objects;
import lombok.Builder;

/** @param tracert the route of the client's machine: 5 IPv4 addresses */
@Builder(toBuilder = true)
public record EnterWorld(
        byte[] tracert, int unknown1, int unknown2, int unknown3, int unknown4, byte[] unknown5, int unknown6)
        implements GameClientPacket {
    public static final int TRACERT_BYTES = 5 * 4;
    public static final int UNKNOWN5_BYTES = 64;

    public EnterWorld {
        Objects.requireNonNull(tracert, "tracert");
        Objects.requireNonNull(unknown5, "unknown5");
        if (tracert.length != TRACERT_BYTES) {
            throw new IllegalArgumentException("A tracert has " + TRACERT_BYTES + " bytes, not " + tracert.length);
        }
        if (unknown5.length != UNKNOWN5_BYTES) {
            throw new IllegalArgumentException("unknown5 has " + UNKNOWN5_BYTES + " bytes, not " + unknown5.length);
        }
        tracert = tracert.clone();
        unknown5 = unknown5.clone();
    }

    public static EnterWorld decode(ByteBuf body) {
        return Bodies.parse("EnterWorld", body, in -> {
            final byte[] tracert = new byte[TRACERT_BYTES];
            in.readBytes(tracert);
            final EnterWorldBuilder packet = EnterWorld.builder()
                    .tracert(tracert)
                    .unknown1(in.readIntLE())
                    .unknown2(in.readIntLE())
                    .unknown3(in.readIntLE())
                    .unknown4(in.readIntLE());
            final byte[] unknown5 = new byte[UNKNOWN5_BYTES];
            in.readBytes(unknown5);
            return packet.unknown5(unknown5).unknown6(in.readIntLE()).build();
        });
    }

    @Override
    public void encode(ByteBuf out) {
        out.writeByte(GameClientOpcode.ENTER_WORLD.opcode());
        out.writeBytes(tracert);
        out.writeIntLE(unknown1);
        out.writeIntLE(unknown2);
        out.writeIntLE(unknown3);
        out.writeIntLE(unknown4);
        out.writeBytes(unknown5);
        out.writeIntLE(unknown6);
    }

    @Override
    public byte[] tracert() {
        return tracert.clone();
    }

    @Override
    public byte[] unknown5() {
        return unknown5.clone();
    }

    @Override
    public boolean equals(Object other) {
        return (other instanceof EnterWorld that)
                && Arrays.equals(tracert, that.tracert)
                && (unknown1 == that.unknown1)
                && (unknown2 == that.unknown2)
                && (unknown3 == that.unknown3)
                && (unknown4 == that.unknown4)
                && Arrays.equals(unknown5, that.unknown5)
                && (unknown6 == that.unknown6);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                Arrays.hashCode(tracert), unknown1, unknown2, unknown3, unknown4, Arrays.hashCode(unknown5), unknown6);
    }

    /** Prints none of the values: they come from the client's machine or have no known meaning. */
    @Override
    public String toString() {
        return "EnterWorld[]";
    }
}
