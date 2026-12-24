/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;

/** The list of the teams before a game: an int that names the change, and the change. */
public record SExBlockUpsetList(Change change) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x098);
        change.write(out);
    }

    public sealed interface Change permits Numbers, Teams, Joined {
        void write(ByteBuf out);
    }

    /** A change that is told in ints alone. */
    public record Numbers(List<Integer> numbers) implements Change {
        @Override
        public void write(ByteBuf out) {
            numbers.forEach(out::writeIntLE);
        }
    }

    public record Teams(int room, List<Member> blue, List<Member> red) implements Change {
        @Override
        public void write(ByteBuf out) {
            out.writeIntLE(0);
            out.writeIntLE(room);
            out.writeIntLE(-1);
            out.writeIntLE(blue.size());
            blue.forEach(member -> member.write(out));
            out.writeIntLE(red.size());
            red.forEach(member -> member.write(out));
        }
    }

    public record Joined(boolean red, Member member) implements Change {
        @Override
        public void write(ByteBuf out) {
            out.writeIntLE(1);
            out.writeIntLE(-1);
            out.writeIntLE(red ? 1 : 0);
            member.write(out);
        }
    }

    public record Member(int objectId, String name) {
        private void write(ByteBuf out) {
            out.writeIntLE(objectId);
            Wire.writeString(out, name);
        }
    }
}
