/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** Items that share a reuse cannot be used for a while. */
@Builder(toBuilder = true)
public record SExUseSharedGroupItem(int itemId, int reuseGroup, int leftSeconds, int totalSeconds)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x04B);
        out.writeIntLE(itemId);
        out.writeIntLE(reuseGroup);
        out.writeIntLE(leftSeconds);
        out.writeIntLE(totalSeconds);
    }
}
