/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** The automatic use of shots is on or off. */
@Builder(toBuilder = true)
public record SExAutoSoulshot(int itemId, boolean active, AutoShotKind kind) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x0C);
        out.writeIntLE(itemId);
        out.writeIntLE(active ? 1 : 0);
        out.writeIntLE(kind.ordinal());
    }
}
