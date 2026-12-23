/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** What it costs to take the options off an item. No real client has confirmed it. */
@Builder(toBuilder = true)
public record SExPutVariationCancelResult(int objectId, int itemTemplateId, int option1, int option2, long adena)
        implements WirePacket {
    private static final int SUCCESS = 1;

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x58);
        out.writeIntLE(objectId);
        out.writeIntLE(itemTemplateId);
        out.writeIntLE(option1);
        out.writeIntLE(option2);
        // A third option, which later chronicles have.
        out.writeZero(Integer.BYTES);
        out.writeLongLE(adena);
        out.writeIntLE(SUCCESS);
    }
}
