/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * Another player asks for an exchange.
 *
 * @param level shown in the question
 */
@Builder(toBuilder = true)
public record STradeRequest(int objectId, int level) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x70);
        out.writeIntLE(objectId);
        out.writeIntLE(level);
    }
}
