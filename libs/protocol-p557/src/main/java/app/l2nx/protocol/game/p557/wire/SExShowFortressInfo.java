/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

public record SExShowFortressInfo(List<Fortress> fortresses) implements WirePacket {
    public SExShowFortressInfo {
        fortresses = List.copyOf(fortresses);
    }

    @Builder(toBuilder = true)
    public record Fortress(int fortressId, String owner, boolean underSiege, int ownedSeconds) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x015);
        out.writeIntLE(fortresses.size());
        for (Fortress fortress : fortresses) {
            out.writeIntLE(fortress.fortressId());
            Wire.writeString(out, fortress.owner());
            out.writeIntLE(fortress.underSiege() ? 1 : 0);
            out.writeIntLE(fortress.ownedSeconds());
        }
    }
}
