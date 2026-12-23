/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;

/** One page of the players who look for a party. No real client confirms it. */
public record SExListPartyMatchingWaitingRoom(int total, List<Seeker> seekers) implements WirePacket {
    public SExListPartyMatchingWaitingRoom {
        seekers = List.copyOf(seekers);
    }

    /** @param locked the reflections the player may not enter yet */
    public record Seeker(String name, int classId, int level, int region, List<Integer> locked) {
        public Seeker {
            locked = List.copyOf(locked);
        }
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x36);
        out.writeIntLE(total);
        out.writeIntLE(seekers.size());
        for (Seeker seeker : seekers) {
            Wire.writeString(out, seeker.name());
            out.writeIntLE(seeker.classId());
            out.writeIntLE(seeker.level());
            out.writeIntLE(seeker.region());
            out.writeIntLE(seeker.locked().size());
            seeker.locked().forEach(out::writeIntLE);
        }
    }
}
