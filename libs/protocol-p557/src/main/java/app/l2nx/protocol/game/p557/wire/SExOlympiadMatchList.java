/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** The same number as {@link SExOlympiadMatchResult}, told apart by the first int. */
public record SExOlympiadMatchList(List<Match> matches) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x0D8);
        out.writeIntLE(0);
        out.writeIntLE(matches.size());
        out.writeIntLE(0);
        matches.forEach(match -> match.write(out));
    }

    /**
     * @param type 1 of any classes, 2 of one class, -1 of teams
     * @param state 1 before the fight, 2 in it
     */
    @Builder(toBuilder = true)
    public record Match(int stadium, int type, int state, String first, String second) {
        private void write(ByteBuf out) {
            out.writeIntLE(stadium);
            out.writeIntLE(type);
            out.writeIntLE(state);
            Wire.writeString(out, first);
            Wire.writeString(out, second);
        }
    }
}
