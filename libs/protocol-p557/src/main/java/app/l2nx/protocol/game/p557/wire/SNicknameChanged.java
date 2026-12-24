/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** @param title {@code null} for one without a title */
@Builder(toBuilder = true)
public record SNicknameChanged(int objectId, String title) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xCC);
        out.writeIntLE(objectId);
        Wire.writeString(out, title);
    }
}
