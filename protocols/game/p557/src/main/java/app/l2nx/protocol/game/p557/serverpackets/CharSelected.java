/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.Bodies;
import app.l2nx.codec.Wire;
import app.l2nx.protocol.game.p557.OptionalText;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import lombok.Builder;

/**
 * The selected character up to its level. The bytes the server sends after the level are not carried: read ignores
 * them and write sends none.
 *
 * @param title {@code null} for none
 * @param playOk1 the session key part the login server handed out
 */
@Builder(toBuilder = true)
public record CharSelected(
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
        int level)
        implements GameServerPacket {
    public CharSelected {
        Objects.requireNonNull(name, "name");
        OptionalText.requireNotEmpty(title, "title");
    }

    public static CharSelected read(ByteBuf body) {
        return Bodies.parse("CharSelected", body, in -> {
            final CharSelectedBuilder packet = CharSelected.builder()
                    .name(Wire.readString(in))
                    .objectId(in.readIntLE())
                    .title(OptionalText.read(in))
                    .playOk1(in.readIntLE())
                    .clanId(in.readIntLE());
            in.skipBytes(4);
            packet.sex(in.readIntLE()).race(in.readIntLE()).classId(in.readIntLE());
            in.skipBytes(4);
            return packet.x(in.readIntLE())
                    .y(in.readIntLE())
                    .z(in.readIntLE())
                    .currentHp(in.readDoubleLE())
                    .currentMp(in.readDoubleLE())
                    .sp(in.readLongLE())
                    .exp(in.readLongLE())
                    .level(in.readIntLE())
                    .build();
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(GameServerOpcode.CHARACTER_SELECTED.opcode());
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
    }
}
