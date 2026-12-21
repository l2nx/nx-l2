/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import app.l2nx.protocol.game.p557.OptionalText;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import lombok.Builder;

/**
 * The selected character. The record of l2-protocol ends after the level, short of what the client gets.
 *
 * @param title {@code null} for none
 * @param playOk1 the session key part the login server handed out
 * @param reputation signed: negative is the player-kill penalty
 */
@Builder(toBuilder = true)
public record SCharacterSelected(
        String name,
        int objectId,
        String title,
        int playOk1,
        int clanId,
        int sex,
        int race,
        int classId,
        int x,
        int y,
        int z,
        double currentHp,
        double currentMp,
        long sp,
        long exp,
        int level,
        int reputation,
        int pkKills,
        int gameMinute)
        implements WirePacket {
    private static final int TAIL = 84;

    public SCharacterSelected {
        Objects.requireNonNull(name, "name");
        OptionalText.requireNotEmpty(title, "title");
    }

    public static SCharacterSelected read(ByteBuf body) {
        return Bodies.parse("SCharacterSelected", body, in -> {
            final SCharacterSelectedBuilder packet = builder()
                    .name(Wire.readString(in))
                    .objectId(in.readIntLE())
                    .title(OptionalText.read(in))
                    .playOk1(in.readIntLE())
                    .clanId(in.readIntLE());
            in.skipBytes(4);
            packet.sex(in.readIntLE()).race(in.readIntLE()).classId(in.readIntLE());
            in.skipBytes(4);
            packet.x(in.readIntLE())
                    .y(in.readIntLE())
                    .z(in.readIntLE())
                    .currentHp(in.readDoubleLE())
                    .currentMp(in.readDoubleLE())
                    .sp(in.readLongLE())
                    .exp(in.readLongLE())
                    .level(in.readIntLE())
                    .reputation(in.readIntLE())
                    .pkKills(in.readIntLE())
                    .gameMinute(in.readIntLE());
            in.skipBytes(4 + 4 + TAIL);
            return packet.build();
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x0B);
        Wire.writeString(out, name);
        out.writeIntLE(objectId);
        Wire.writeString(out, title);
        out.writeIntLE(playOk1);
        out.writeIntLE(clanId);
        out.writeIntLE(0);
        out.writeIntLE(sex);
        out.writeIntLE(race);
        out.writeIntLE(classId);
        out.writeIntLE(1);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
        out.writeDoubleLE(currentHp);
        out.writeDoubleLE(currentMp);
        out.writeLongLE(sp);
        out.writeLongLE(exp);
        out.writeIntLE(level);
        out.writeIntLE(reputation);
        out.writeIntLE(pkKills);
        out.writeIntLE(gameMinute);
        out.writeIntLE(0);
        out.writeIntLE(classId);
        out.writeZero(TAIL);
    }
}
