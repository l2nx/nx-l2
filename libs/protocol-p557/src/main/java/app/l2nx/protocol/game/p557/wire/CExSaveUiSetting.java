/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;
import java.util.Arrays;

/** The key mapping of the character, in the client's own layout. */
public record CExSaveUiSetting(byte[] mapping) implements WirePacket {
    public static final int EX_OPCODE = 0x22;

    public CExSaveUiSetting {
        mapping = mapping.clone();
    }

    public static CExSaveUiSetting decode(ByteBuf body) {
        return Bodies.parse("CExSaveUiSetting", body, in -> {
            final int length = in.readIntLE();
            if ((length < 0) || (length > in.readableBytes())) {
                throw new PacketDecodeException(
                        "A key mapping of " + length + " bytes in a frame of " + in.readableBytes());
            }
            final byte[] mapping = new byte[length];
            in.readBytes(mapping);
            return new CExSaveUiSetting(mapping);
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
        out.writeIntLE(mapping.length);
        out.writeBytes(mapping);
    }

    @Override
    public byte[] mapping() {
        return mapping.clone();
    }

    @Override
    public boolean equals(Object other) {
        return (other instanceof CExSaveUiSetting that) && Arrays.equals(mapping, that.mapping);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(mapping);
    }
}
