/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.Bodies;
import app.l2nx.codec.PacketDecodeException;
import app.l2nx.codec.Wire;
import app.l2nx.protocol.game.p557.OptionalText;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import lombok.Builder;

/**
 * Another character in sight: a cached block, then a realtime one, each with a leading size short. Equipment, speeds,
 * appearance, cubics, effects and points are not carried: write sends 0 or empty lists, read skips them.
 *
 * @param reputation signed: negative is the player-kill penalty
 * @param title {@code null} for none
 * @param vehicleId object id of the boat or airship ridden, 0 for none
 */
@Builder(toBuilder = true)
public record ExCharInfo(
        int objectId,
        int race,
        int sex,
        int rootClassId,
        int pvpFlag,
        int reputation,
        String title,
        int clanId,
        int allianceId,
        int classId,
        int x,
        int y,
        int z,
        int vehicleId,
        String name,
        boolean dead)
        implements GameServerPacket {
    private static final int SIZE = 2;
    private static final int CACHED_BYTES = 417;
    private static final int REALTIME_BYTES = 32;
    private static final int PAPERDOLL_BYTES = SIZE + (12 * 4);
    private static final int VARIATIONS = 6;
    private static final int VARIATION_BYTES = SIZE + (3 * 4);
    private static final int VISUAL_BYTES = SIZE + (10 * 4);
    // Attack speeds, eight move speeds, two multipliers and the collision as floats, hair style, hair colour and face.
    private static final int BEFORE_TITLE = (2 * 4) + (8 * 4) + (4 * 4) + (3 * 4);
    // Sitting, running, in combat, mount type and private store.
    private static final int BEFORE_CUBICS = 5;
    // Matching room, water or flight, recommendations and the mount NPC.
    private static final int BEFORE_CLASS = 1 + 1 + 2 + 4;
    // Foot effect, four enchant glows, event team, large clan icon, noblesse, hero, fishing and the bait location.
    private static final int AFTER_CLASS = 4 + 5 + 4 + 3 + (3 * 4);
    // Colours, heading, social class, clan and cursed weapon data, transformation, agathion, restraint, points.
    private static final int BEFORE_ABNORMALS = 4 + 4 + 1 + 2 + 4 + 1 + 4 + 4 + 4 + 1 + (5 * 4) + 1;
    // True hero, hair accessory, ability point grade, cursed weapon class, AFK animation, rank and fame.
    private static final int BEFORE_SECOND_CLASS = 3 + (3 * 4) + 2;
    // Pet colour, server id and sub agathions.
    private static final int TAIL = 3 * 4;

    public ExCharInfo {
        Objects.requireNonNull(name, "name");
        OptionalText.requireNotEmpty(title, "title");
    }

    public static ExCharInfo read(ByteBuf body) {
        return Bodies.parse("ExCharInfo", body, in -> {
            final ExCharInfoBuilder packet = ExCharInfo.builder();
            final ByteBuf cached = block(in);
            packet.objectId(cached.readIntLE())
                    .race(cached.readUnsignedShortLE())
                    .sex(cached.readUnsignedByte())
                    .rootClassId(cached.readIntLE());
            block(cached);
            for (int i = 0; i < VARIATIONS; i++) {
                block(cached);
            }
            cached.skipBytes(1);
            block(cached);
            packet.pvpFlag(cached.readUnsignedByte()).reputation(cached.readIntLE());
            cached.skipBytes(BEFORE_TITLE);
            packet.title(OptionalText.readSized(cached)).clanId(cached.readIntLE());
            cached.skipBytes(4);
            packet.allianceId(cached.readIntLE());
            cached.skipBytes(4 + BEFORE_CUBICS);
            final int cubics = Bodies.count(cached.readIntLE(), cached, 2);
            cached.skipBytes((2 * cubics) + BEFORE_CLASS);
            packet.classId(cached.readIntLE());

            final ByteBuf realtime = block(in);
            realtime.skipBytes(2);
            return packet.x(realtime.readIntLE())
                    .y(realtime.readIntLE())
                    .z(realtime.readIntLE())
                    .vehicleId(realtime.readIntLE())
                    .name(Wire.readSizedString(realtime))
                    .dead(realtime.readByte() != 0)
                    .build();
        });
    }

    @Override
    public void write(ByteBuf out) {
        GameServerExOpcode.EX_CHAR_INFO.write(out);
        out.writeShortLE(CACHED_BYTES + (2 * OptionalText.units(title)));
        out.writeIntLE(objectId);
        out.writeShortLE(race);
        out.writeByte(sex);
        out.writeIntLE(rootClassId);
        out.writeShortLE(PAPERDOLL_BYTES);
        out.writeZero(PAPERDOLL_BYTES - SIZE);
        for (int i = 0; i < VARIATIONS; i++) {
            out.writeShortLE(VARIATION_BYTES);
            out.writeZero(VARIATION_BYTES - SIZE);
        }
        out.writeByte(0);
        out.writeShortLE(VISUAL_BYTES);
        out.writeZero(VISUAL_BYTES - SIZE);
        out.writeByte(pvpFlag);
        out.writeIntLE(reputation);
        out.writeZero(BEFORE_TITLE);
        OptionalText.writeSized(out, title);
        out.writeIntLE(clanId);
        out.writeIntLE(0);
        out.writeIntLE(allianceId);
        out.writeIntLE(0);
        out.writeZero(BEFORE_CUBICS);
        out.writeIntLE(0);
        out.writeZero(BEFORE_CLASS);
        out.writeIntLE(classId);
        out.writeZero(AFTER_CLASS + BEFORE_ABNORMALS);
        out.writeIntLE(0);
        out.writeZero(BEFORE_SECOND_CLASS);
        out.writeIntLE(classId);
        out.writeZero(TAIL);

        out.writeShortLE(REALTIME_BYTES + (2 * name.length()));
        out.writeZero(2);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
        out.writeIntLE(vehicleId);
        Wire.writeSizedString(out, name);
        out.writeByte(dead ? 1 : 0);
        out.writeZero(1 + 4 + 4);
    }

    /** @return the block's bytes after its size short, which counts itself */
    private static ByteBuf block(ByteBuf in) {
        final int size = in.readUnsignedShortLE();
        if (size < SIZE) {
            throw new PacketDecodeException("ExCharInfo block is " + size + " bytes, less than its size");
        }
        return in.readSlice(size - SIZE);
    }
}
