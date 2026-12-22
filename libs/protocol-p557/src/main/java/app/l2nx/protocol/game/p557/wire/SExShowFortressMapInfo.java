/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

@Builder(toBuilder = true)
public record SExShowFortressMapInfo(int fortressId, boolean underSiege, int barracks, List<Boolean> taken)
        implements WirePacket {
    public SExShowFortressMapInfo {
        taken = List.copyOf(taken);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x07E);
        out.writeIntLE(fortressId);
        out.writeIntLE(underSiege ? 1 : 0);
        out.writeIntLE(barracks);
        for (boolean one : taken) {
            out.writeIntLE(one ? 1 : 0);
        }
    }
}
