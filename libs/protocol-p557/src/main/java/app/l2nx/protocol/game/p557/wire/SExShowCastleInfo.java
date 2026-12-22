/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

public record SExShowCastleInfo(List<Castle> castles) implements WirePacket {
    public SExShowCastleInfo {
        castles = List.copyOf(castles);
    }

    @Builder(toBuilder = true)
    public record Castle(int castleId, String owner, int taxPercent, int siegeEpochSeconds, boolean underSiege) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x014);
        out.writeIntLE(castles.size());
        for (Castle castle : castles) {
            out.writeIntLE(castle.castleId());
            Wire.writeString(out, castle.owner());
            out.writeIntLE(castle.taxPercent());
            out.writeIntLE(castle.siegeEpochSeconds());
            out.writeBoolean(castle.underSiege());
            out.writeByte(0);
        }
    }
}
