/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

public record SExReplyDominionInfo(List<Dominion> dominions) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x093);
        out.writeIntLE(dominions.size());
        dominions.forEach(dominion -> dominion.write(out));
    }

    /** @param start of the war, in seconds */
    @Builder(toBuilder = true)
    public record Dominion(int id, String name, String ownerName, List<Integer> wards, int start) {
        private void write(ByteBuf out) {
            out.writeIntLE(id);
            Wire.writeString(out, name);
            Wire.writeString(out, ownerName);
            out.writeIntLE(wards.size());
            wards.forEach(out::writeIntLE);
            out.writeIntLE(start);
        }
    }
}
