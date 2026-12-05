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
 * Bit-mask-announced components, {@code null} when absent; all but the relation carry a leading size short. Read
 * stops after the inventory limit (later components may lack a size); values not carried are written as 0.
 */
@Builder(toBuilder = true)
public record UserInfo(
        int objectId,
        Integer relation,
        BasicInfo basicInfo,
        MaxPoints maxPoints,
        CurrentPoints currentPoints,
        Position position,
        Clan clan,
        Social social,
        VitalityFame vitalityFame,
        Integer inventoryLimit)
        implements GameServerPacket {
    public static final int COMPONENTS = 30;

    private static final int RELATION = 0x00;
    private static final int BASIC_INFO = 0x01;
    private static final int MAX_POINTS = 0x03;
    private static final int CURRENT_POINTS = 0x04;
    private static final int POSITION = 0x0A;
    private static final int CLAN = 0x0F;
    private static final int SOCIAL = 0x10;
    private static final int VITALITY_FAME = 0x11;
    private static final int INVENTORY_LIMIT = 0x15;
    private static final int LAST_READ = INVENTORY_LIMIT;
    private static final int HERO = 2;

    private static final int MASK_BYTES = (COMPONENTS + 7) / 8;
    private static final int SIZE = 2;
    private static final int HINT_BASE = 5;
    private static final int RELATION_BYTES = 4;
    private static final int BASIC_INFO_BYTES = SIZE + 2 + 3 + (4 * 4);
    private static final int MAX_POINTS_BYTES = SIZE + (3 * 4);
    private static final int CURRENT_POINTS_BYTES = SIZE + (3 * 4) + (2 * 8) + 8 + 1;
    private static final int POSITION_BYTES = SIZE + (4 * 4);
    // Clan subunit, the two clan icons, privileges, leader, alliance icon and the matching room around the ids.
    private static final int CLAN_BYTES = SIZE + 2 + 2 + (4 * 4) + 1 + (2 * 4) + 1;
    // Social class, then recommendations, AFK animation and two unknown values after the kills.
    private static final int SOCIAL_BYTES = SIZE + 1 + 4 + 3 + (2 * 4) + (2 * 2) + (3 * 4);
    private static final int SOCIAL_TAIL = (2 * 2) + (3 * 4);
    // Vitality bonus between the values; raid points, henna gauge and two unknown bytes after them.
    private static final int VITALITY_FAME_BYTES = SIZE + 4 + 1 + 4 + 4 + 1 + 2 + 1;
    private static final int VITALITY_FAME_TAIL = 4 + 1 + 2 + 1;
    // Mount before the limit; cursed weapon level and two unknown values after it.
    private static final int INVENTORY_LIMIT_BYTES = SIZE + 2 + 4 + 1 + (2 * 4);
    private static final int INVENTORY_LIMIT_TAIL = 1 + (2 * 4);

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

    /**
     * @param title {@code null} for none
     * @param clanId 0 outside a clan
     * @param allianceId 0 outside an alliance
     */
    @Builder(toBuilder = true)
    public record Clan(String title, int clanId, int allianceId) {
        public Clan {
            OptionalText.requireNotEmpty(title, "title");
        }
    }

    /** @param reputation signed: negative is the player-kill penalty */
    @Builder(toBuilder = true)
    public record Social(int pvpFlag, int reputation, boolean noblesse, boolean hero, int pkKills, int pvpKills) {}

    @Builder(toBuilder = true)
    public record VitalityFame(int vitality, int fame) {}

    public static UserInfo read(ByteBuf body) {
        return Bodies.parse("UserInfo", body, in -> {
            final UserInfoBuilder packet = UserInfo.builder().objectId(in.readIntLE());
            in.skipBytes(4);
            final int bits = in.readUnsignedShortLE();
            final int mask = in.readerIndex();
            in.skipBytes((bits + 7) / 8);
            for (int component = 0; component <= Math.min(bits - 1, LAST_READ); component++) {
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
                    case CLAN -> packet.clan(readClan(in.readSlice(length)));
                    case SOCIAL -> packet.social(readSocial(in.readSlice(length)));
                    case VITALITY_FAME -> packet.vitalityFame(readVitalityFame(in.readSlice(length)));
                    case INVENTORY_LIMIT -> packet.inventoryLimit(readInventoryLimit(in.readSlice(length)));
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
        if (clan != null) {
            mark(mask, CLAN);
            hint += clanBytes(clan);
        }
        if (social != null) {
            mark(mask, SOCIAL);
            hint += SOCIAL_BYTES;
        }
        if (vitalityFame != null) {
            mark(mask, VITALITY_FAME);
            hint += VITALITY_FAME_BYTES;
        }
        if (inventoryLimit != null) {
            mark(mask, INVENTORY_LIMIT);
            hint += INVENTORY_LIMIT_BYTES;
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
        if (clan != null) {
            out.writeShortLE(clanBytes(clan));
            OptionalText.writeSized(out, clan.title());
            out.writeShortLE(0);
            out.writeIntLE(clan.clanId());
            out.writeZero((3 * 4) + 1);
            out.writeIntLE(clan.allianceId());
            out.writeZero(4 + 1);
        }
        if (social != null) {
            out.writeShortLE(SOCIAL_BYTES);
            out.writeByte(social.pvpFlag());
            out.writeIntLE(social.reputation());
            out.writeByte(social.noblesse() ? 1 : 0);
            out.writeByte(social.hero() ? HERO : 0);
            out.writeByte(0);
            out.writeIntLE(social.pkKills());
            out.writeIntLE(social.pvpKills());
            out.writeZero(SOCIAL_TAIL);
        }
        if (vitalityFame != null) {
            out.writeShortLE(VITALITY_FAME_BYTES);
            out.writeIntLE(vitalityFame.vitality());
            out.writeByte(0);
            out.writeIntLE(vitalityFame.fame());
            out.writeZero(VITALITY_FAME_TAIL);
        }
        if (inventoryLimit != null) {
            out.writeShortLE(INVENTORY_LIMIT_BYTES);
            out.writeShortLE(0);
            out.writeIntLE(inventoryLimit);
            out.writeZero(INVENTORY_LIMIT_TAIL);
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

    private static int clanBytes(Clan clan) {
        return CLAN_BYTES + (2 * OptionalText.units(clan.title()));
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

    private static Clan readClan(ByteBuf in) {
        final String title = OptionalText.readSized(in);
        in.skipBytes(2);
        final int clanId = in.readIntLE();
        in.skipBytes((3 * 4) + 1);
        return Clan.builder()
                .title(title)
                .clanId(clanId)
                .allianceId(in.readIntLE())
                .build();
    }

    private static Social readSocial(ByteBuf in) {
        final Social.SocialBuilder social = Social.builder()
                .pvpFlag(in.readUnsignedByte())
                .reputation(in.readIntLE())
                .noblesse(in.readByte() != 0)
                .hero(in.readByte() != 0);
        in.skipBytes(1);
        return social.pkKills(in.readIntLE()).pvpKills(in.readIntLE()).build();
    }

    private static VitalityFame readVitalityFame(ByteBuf in) {
        final int vitality = in.readIntLE();
        in.skipBytes(1);
        return VitalityFame.builder().vitality(vitality).fame(in.readIntLE()).build();
    }

    private static int readInventoryLimit(ByteBuf in) {
        in.skipBytes(2);
        return in.readIntLE();
    }
}
