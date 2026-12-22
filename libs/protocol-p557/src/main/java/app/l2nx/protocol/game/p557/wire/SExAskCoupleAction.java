/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record SExAskCoupleAction(int actionId, int askerId) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x0BF);
        out.writeIntLE(actionId);
        out.writeIntLE(askerId);
    }
}
