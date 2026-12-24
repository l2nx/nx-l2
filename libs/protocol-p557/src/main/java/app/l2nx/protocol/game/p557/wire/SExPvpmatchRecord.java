/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;

/**
 * @param phase 0 before a match, 1 in it, 2 after it
 * @param winner 1 for the blue team, 2 for the red one, 0 for none
 */
public record SExPvpmatchRecord(int phase, int winner, Side blue, Side red) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x07F);
        out.writeIntLE(phase);
        out.writeIntLE(winner);
        out.writeIntLE(winner == 0 ? 0 : 3 - winner);
        out.writeIntLE(blue.kills());
        out.writeIntLE(red.kills());
        blue.write(out);
        red.write(out);
    }

    public record Side(int kills, List<Fighter> fighters) {
        private void write(ByteBuf out) {
            out.writeIntLE(fighters.size());
            for (Fighter fighter : fighters) {
                Wire.writeString(out, fighter.name());
                out.writeIntLE(fighter.kills());
                out.writeIntLE(fighter.deaths());
            }
        }
    }

    public record Fighter(String name, int kills, int deaths) {}
}
