/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

public record SExHeroList(int serverId, List<Hero> heroes) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x07A);
        out.writeIntLE(heroes.size());
        heroes.forEach(hero -> hero.write(out, serverId));
    }

    @Builder(toBuilder = true)
    public record Hero(
            String name, int classId, String clanName, int clanCrestId, String allyName, int allyCrestId, int times) {
        private void write(ByteBuf out, int serverId) {
            Wire.writeString(out, name);
            out.writeIntLE(classId);
            Wire.writeString(out, clanName);
            out.writeIntLE(clanCrestId);
            Wire.writeString(out, allyName);
            out.writeIntLE(allyCrestId);
            out.writeIntLE(times);
            out.writeIntLE(serverId);
            out.writeZero(1);
        }
    }
}
