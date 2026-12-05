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

/**
 * Sent in clear. A client of another protocol may send the version alone and must still get its refusal, so an empty
 * {@code aacBlock} stands for a version-only body in both decode and encode.
 *
 * @param playOk2 the value the client sends in {@link AuthLogin#playOk2()}
 * @param aacBlock {@link #AAC_BLOCK_BYTES} bytes of the client's anti-cheat, or none
 */
@Builder(toBuilder = true)
public record ProtocolVersion(int version, int unknown1, int playOk2, byte[] aacBlock) implements GameClientPacket {
    public static final int AAC_BLOCK_BYTES = 260;

    private static final int TAIL_BYTES = (2 * Integer.BYTES) + AAC_BLOCK_BYTES;

    public ProtocolVersion {
        Objects.requireNonNull(aacBlock, "aacBlock");
        if (aacBlock.length == 0) {
            if ((unknown1 != 0) || (playOk2 != 0)) {
                throw new IllegalArgumentException("The version alone carries neither unknown1 nor playOk2");
            }
        } else if (aacBlock.length != AAC_BLOCK_BYTES) {
            throw new IllegalArgumentException(
                    "An AAC block has " + AAC_BLOCK_BYTES + " bytes, not " + aacBlock.length);
        }
        aacBlock = aacBlock.clone();
    }

    public static ProtocolVersion decode(ByteBuf body) {
        return Bodies.parse("ProtocolVersion", body, in -> {
            final ProtocolVersionBuilder packet = ProtocolVersion.builder().version(in.readIntLE());
            if (in.readableBytes() < TAIL_BYTES) {
                return packet.aacBlock(new byte[0]).build();
            }
            packet.unknown1(in.readIntLE()).playOk2(in.readIntLE());
            final byte[] aacBlock = new byte[AAC_BLOCK_BYTES];
            in.readBytes(aacBlock);
            return packet.aacBlock(aacBlock).build();
        });
    }

    @Override
    public void encode(ByteBuf out) {
        out.writeByte(GameClientOpcode.PROTOCOL_VERSION.opcode());
        out.writeIntLE(version);
        if (aacBlock.length != 0) {
            out.writeIntLE(unknown1);
            out.writeIntLE(playOk2);
            out.writeBytes(aacBlock);
        }
    }

    @Override
    public byte[] aacBlock() {
        return aacBlock.clone();
    }

    @Override
    public boolean equals(Object other) {
        return (other instanceof ProtocolVersion that)
                && (version == that.version)
                && (unknown1 == that.unknown1)
                && (playOk2 == that.playOk2)
                && Arrays.equals(aacBlock, that.aacBlock);
    }

    @Override
    public int hashCode() {
        return (31 * Objects.hash(version, unknown1, playOk2)) + Arrays.hashCode(aacBlock);
    }

    /** Prints neither the session key nor the AAC block. */
    @Override
    public String toString() {
        return "ProtocolVersion[version=" + version + "]";
    }
}
