/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** @param picture {@code null} when there is none */
public record SAllianceCrest(int crestId, int clanId, byte[] picture) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xAF);
        out.writeIntLE(crestId);
        out.writeIntLE(clanId);
        final int length = picture == null ? 0 : picture.length;
        // The size of the picture, and the length of the array it comes in.
        out.writeIntLE(length);
        out.writeIntLE(length);
        if (picture != null) {
            out.writeBytes(picture);
        }
    }
}
