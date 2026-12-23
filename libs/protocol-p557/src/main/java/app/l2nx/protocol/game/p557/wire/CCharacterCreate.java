/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import lombok.Builder;

/**
 * The base stats the client repeats after the class id follow from it and are not carried: decode skips them, write
 * sends 0. So are the four zero bytes behind the face.
 *
 * @param name as sent, bounded only by the frame: the server answers a name of any length with a failure reason, which
 *     a decode error would never reach
 */
@Builder(toBuilder = true)
public record CCharacterCreate(
        String name, int race, boolean female, int classId, int hairStyle, int hairColor, int face)
        implements WirePacket {
    public static final int OPCODE = 0x0C;

    private static final int BASE_STATS = 6 * Integer.BYTES;
    private static final int TAIL = Integer.BYTES;

    public CCharacterCreate {
        Objects.requireNonNull(name, "name");
    }

    public static CCharacterCreate decode(ByteBuf body) {
        return Bodies.parse("CCharacterCreate", body, in -> {
            final CCharacterCreateBuilder packet = builder()
                    .name(Wire.readString(in))
                    .race(in.readIntLE())
                    .female(in.readIntLE() != 0)
                    .classId(in.readIntLE());
            in.skipBytes(BASE_STATS);
            packet.hairStyle(in.readIntLE()).hairColor(in.readIntLE()).face(in.readIntLE());
            in.skipBytes(TAIL);
            return packet.build();
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        Wire.writeString(out, name);
        out.writeIntLE(race);
        out.writeIntLE(female ? 1 : 0);
        out.writeIntLE(classId);
        out.writeZero(BASE_STATS);
        out.writeIntLE(hairStyle);
        out.writeIntLE(hairColor);
        out.writeIntLE(face);
        out.writeZero(TAIL);
    }
}
