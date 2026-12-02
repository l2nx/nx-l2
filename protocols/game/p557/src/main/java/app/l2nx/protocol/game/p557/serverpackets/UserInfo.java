/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.Bodies;
import app.l2nx.codec.PacketDecodeException;
import app.l2nx.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import lombok.Builder;

/**
 * The player's own character as bit-mask-announced components; a component left out is {@code null}. Each but the
 * relation carries a leading size short: read skips unknown components by it and stops after the position, since some
 * servers send later components without a size.
 */
@Builder(toBuilder = true)
public record UserInfo(
        int objectId,
        Integer relation,
        BasicInfo basicInfo,
        MaxPoints maxPoints,
        CurrentPoints currentPoints,
        Position position)
        implements GameServerPacket {
    public static final int COMPONENTS = 30;

    private static final int RELATION = 0x00;
    private static final int BASIC_INFO = 0x01;
    private static final int MAX_POINTS = 0x03;
    private static final int CURRENT_POINTS = 0x04;
    private static final int POSITION = 0x0A;

    private static final int MASK_BYTES = (COMPONENTS + 7) / 8;
    private static final int SIZE = 2;
    private static final int HINT_BASE = 5;
    private static final int RELATION_BYTES = 4;
    private static final int BASIC_INFO_BYTES = SIZE + 2 + 3 + (4 * 4);
    private static final int MAX_POINTS_BYTES = SIZE + (3 * 4);
    private static final int CURRENT_POINTS_BYTES = SIZE + (3 * 4) + (2 * 8) + 8 + 1;
    private static final int POSITION_BYTES = SIZE + (4 * 4);

    @Builder(toBuilder = true)
    public record BasicInfo(String name, boolean gm, int race, int sex, int rootClassId, int classId, int level) {
        public BasicInfo {
            Objects.requireNonNull(name, "name");
        }
    }

    @Builder(toBuilder = true)
    public record MaxPoints(int maxHp, int maxMp, int maxCp) {}

    /** @param expPercent share of the current level's experience, 0 to 1 */
    @Builder(toBuilder = true)
    public record CurrentPoints(int hp, int mp, int cp, long sp, long exp, double expPercent) {}

    /** @param vehicleId object id of the boat or airship ridden, 0 for none */
    @Builder(toBuilder = true)
    public record Position(int x, int y, int z, int vehicleId) {}

    public static UserInfo read(ByteBuf body) {
        return Bodies.parse("UserInfo", body, in -> {
            final UserInfoBuilder packet = UserInfo.builder().objectId(in.readIntLE());
            in.skipBytes(4);
            final int bits = in.readUnsignedShortLE();
            final int mask = in.readerIndex();
            in.skipBytes((bits + 7) / 8);
            for (int component = 0; component <= Math.min(bits - 1, POSITION); component++) {
                if (!present(in, mask, component)) {
                    continue;
                }
                if (component == RELATION) {
                    packet.relation(in.readIntLE());
                    continue;
                }
                final int size = in.readUnsignedShortLE();
                if (size < SIZE) {
                    throw new PacketDecodeException(
                            "UserInfo component " + component + " is " + size + " bytes, less than its size");
                }
                final int length = size - SIZE;
                switch (component) {
                    case BASIC_INFO -> packet.basicInfo(readBasicInfo(in.readSlice(length)));
                    case MAX_POINTS -> packet.maxPoints(readMaxPoints(in.readSlice(length)));
                    case CURRENT_POINTS -> packet.currentPoints(readCurrentPoints(in.readSlice(length)));
                    case POSITION -> packet.position(readPosition(in.readSlice(length)));
                    default -> in.skipBytes(length);
                }
            }
            return packet.build();
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(GameServerOpcode.USER_INFO.opcode());
        out.writeIntLE(objectId);
        final byte[] mask = new byte[MASK_BYTES];
        int hint = HINT_BASE;
        if (relation != null) {
            mark(mask, RELATION);
            hint += RELATION_BYTES;
        }
        if (basicInfo != null) {
            mark(mask, BASIC_INFO);
            hint += basicInfoBytes(basicInfo);
        }
        if (maxPoints != null) {
            mark(mask, MAX_POINTS);
            hint += MAX_POINTS_BYTES;
        }
        if (currentPoints != null) {
            mark(mask, CURRENT_POINTS);
            hint += CURRENT_POINTS_BYTES;
        }
        if (position != null) {
            mark(mask, POSITION);
            hint += POSITION_BYTES;
        }
        out.writeIntLE(hint);
        out.writeShortLE(COMPONENTS);
        out.writeBytes(mask);
        if (relation != null) {
            out.writeIntLE(relation);
        }
        if (basicInfo != null) {
            out.writeShortLE(basicInfoBytes(basicInfo));
            Wire.writeSizedString(out, basicInfo.name());
            out.writeByte(basicInfo.gm() ? 1 : 0);
            out.writeByte(basicInfo.race());
            out.writeByte(basicInfo.sex());
            out.writeIntLE(basicInfo.rootClassId());
            out.writeIntLE(basicInfo.classId());
            out.writeIntLE(basicInfo.level());
            out.writeIntLE(basicInfo.classId());
        }
        if (maxPoints != null) {
            out.writeShortLE(MAX_POINTS_BYTES);
            out.writeIntLE(maxPoints.maxHp());
            out.writeIntLE(maxPoints.maxMp());
            out.writeIntLE(maxPoints.maxCp());
        }
        if (currentPoints != null) {
            out.writeShortLE(CURRENT_POINTS_BYTES);
            out.writeIntLE(currentPoints.hp());
            out.writeIntLE(currentPoints.mp());
            out.writeIntLE(currentPoints.cp());
            out.writeLongLE(currentPoints.sp());
            out.writeLongLE(currentPoints.exp());
            out.writeDoubleLE(currentPoints.expPercent());
            out.writeByte(0);
        }
        if (position != null) {
            out.writeShortLE(POSITION_BYTES);
            out.writeIntLE(position.x());
            out.writeIntLE(position.y());
            out.writeIntLE(position.z());
            out.writeIntLE(position.vehicleId());
        }
    }

    private static boolean present(ByteBuf in, int mask, int component) {
        return (in.getByte(mask + (component >> 3)) & (0x80 >> (component & 7))) != 0;
    }

    private static void mark(byte[] mask, int component) {
        mask[component >> 3] |= (byte) (0x80 >> (component & 7));
    }

    private static int basicInfoBytes(BasicInfo basicInfo) {
        return BASIC_INFO_BYTES + (2 * basicInfo.name().length());
    }

    private static BasicInfo readBasicInfo(ByteBuf in) {
        return BasicInfo.builder()
                .name(Wire.readSizedString(in))
                .gm(in.readByte() != 0)
                .race(in.readUnsignedByte())
                .sex(in.readUnsignedByte())
                .rootClassId(in.readIntLE())
                .classId(in.readIntLE())
                .level(in.readIntLE())
                .build();
    }

    private static MaxPoints readMaxPoints(ByteBuf in) {
        return MaxPoints.builder()
                .maxHp(in.readIntLE())
                .maxMp(in.readIntLE())
                .maxCp(in.readIntLE())
                .build();
    }

    private static CurrentPoints readCurrentPoints(ByteBuf in) {
        return CurrentPoints.builder()
                .hp(in.readIntLE())
                .mp(in.readIntLE())
                .cp(in.readIntLE())
                .sp(in.readLongLE())
                .exp(in.readLongLE())
                .expPercent(in.readDoubleLE())
                .build();
    }

    private static Position readPosition(ByteBuf in) {
        return Position.builder()
                .x(in.readIntLE())
                .y(in.readIntLE())
                .z(in.readIntLE())
                .vehicleId(in.readIntLE())
                .build();
    }
}
