/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;

public record SExBasicActionList(List<Integer> actionIds) implements WirePacket {
    public SExBasicActionList {
        actionIds = List.copyOf(actionIds);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x060);
        out.writeIntLE(actionIds.size());
        actionIds.forEach(out::writeIntLE);
    }
}
