/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * The sign over the head of the owner of a store.
 *
 * @param title {@code null} without a text
 */
@Builder(toBuilder = true)
public record SPrivateStoreSign(Kind kind, int ownerId, String title) implements WirePacket {
    public enum Kind {
        SELL,
        PACKAGE_SELL,
        BUY,
        WORKSHOP
    }

    @Override
    public void write(ByteBuf out) {
        switch (kind) {
            case SELL -> out.writeByte(0xA2);
            case BUY -> out.writeByte(0xBF);
            case WORKSHOP -> out.writeByte(0xE1);
            case PACKAGE_SELL -> {
                out.writeByte(0xFE);
                out.writeShortLE(0x081);
            }
        }
        out.writeIntLE(ownerId);
        Wire.writeString(out, title);
    }
}
