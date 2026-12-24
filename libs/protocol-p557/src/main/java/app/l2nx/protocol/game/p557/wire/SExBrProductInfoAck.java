/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record SExBrProductInfoAck(int id, int price, int itemTemplateId, int count, int weight, boolean tradable)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x0DB);
        out.writeIntLE(id);
        out.writeIntLE(price);
        out.writeIntLE(1);
        out.writeIntLE(itemTemplateId);
        out.writeIntLE(count);
        out.writeIntLE(weight);
        out.writeIntLE(tradable ? 1 : 0);
    }
}
