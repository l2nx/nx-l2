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
import java.util.ArrayList;
import java.util.List;
import lombok.Builder;

/**
 * A creature in sight that is not a player: a monster, an NPC, a summon. The mask announces 40 components; a block is
 * {@code null} when its component is not in the mask. The attackable flag, the relations and the title travel in a
 * first block sized by a byte, the rest in a second block sized by a short. Components 12, 13, 20 and 21 carry no bytes;
 * 37 to 39 have no known layout and are refused.
 *
 * <p>The visual state and the name flag travel after the clan whatever the mask says, the name flag only when the
 * state is not 0. The second size leaves out the abnormal effects and counts a name two bytes longer than it takes, as
 * the captured servers send it. Read skips both sizes, write computes them.
 *
 * @param spawnAnimation 0 teleported, 1 default, 2 summoned
 * @param mask the 40 components as sent: component 0 in the top bit of the first byte, 39 in the lowest bit
 * @param title {@code null} for none; an empty title in the mask reads as {@code null} too
 * @param npcId the template id; the wire carries it plus 1000000
 * @param vehicleId object id of the boat or airship ridden
 * @param swimOrFly 1 in water, 2 flying
 * @param petEvolutionId captured servers send a summon's template id here and 0 for other creatures
 * @param name {@code null} for none; an empty name in the mask reads as {@code null} too
 * @param reputation signed: negative is the player-kill penalty
 * @param visualState in combat 1, dead 2, targetable 4, name shown 8
 * @param showName {@code null} exactly when the visual state is 0
 * @param abnormalVisualEffects the client ids of the effects drawn on the creature
 */
@Builder(toBuilder = true)
public record NpcInfo(
        int objectId,
        int spawnAnimation,
        long mask,
        Boolean attackable,
        Long relations,
        String title,
        Integer npcId,
        Position position,
        Integer heading,
        Integer vehicleId,
        AttackCastSpeed attackCastSpeed,
        SpeedMultipliers speedMultipliers,
        Equipment equipment,
        Boolean alive,
        Boolean running,
        Integer swimOrFly,
        Integer team,
        Integer enchantEffect,
        Integer flying,
        Integer cloneObjectId,
        Integer petEvolutionId,
        Integer displayEffect,
        Integer transformationId,
        Long currentHp,
        Integer currentMp,
        Long maxHp,
        Integer maxMp,
        Integer summoned,
        FollowInfo followInfo,
        String name,
        Integer nameNpcStringId,
        Integer titleNpcStringId,
        Integer pvpFlag,
        Integer reputation,
        Clan clan,
        int visualState,
        Boolean showName,
        List<Integer> abnormalVisualEffects)
        implements GameServerPacket {
    private static final int NPC_ID_OFFSET = 1_000_000;
    private static final int MASK_BITS = 40;
    private static final int MASK_BYTES = MASK_BITS / 8;

    private static final int ID = 0;
    private static final int ATTACKABLE = 1;
    private static final int RELATIONS = 2;
    private static final int NAME = 3;
    private static final int POSITION = 4;
    private static final int HEADING = 5;
    private static final int VEHICLE_ID = 6;
    private static final int ATK_CAST_SPEED = 7;
    private static final int SPEED_MULTIPLIER = 8;
    private static final int EQUIPPED = 9;
    private static final int ALIVE = 10;
    private static final int RUNNING = 11;
    private static final int SWIM_OR_FLY = 14;
    private static final int TEAM = 15;
    private static final int ENCHANT = 16;
    private static final int FLYING = 17;
    private static final int CLONE = 18;
    private static final int PET_EVOLUTION_ID = 19;
    private static final int DISPLAY_EFFECT = 22;
    private static final int TRANSFORMATION = 23;
    private static final int CURRENT_HP = 24;
    private static final int CURRENT_MP = 25;
    private static final int MAX_HP = 26;
    private static final int MAX_MP = 27;
    private static final int SUMMONED = 28;
    private static final int FOLLOW_INFO = 29;
    private static final int TITLE = 30;
    private static final int NAME_NPCSTRINGID = 31;
    private static final int TITLE_NPCSTRINGID = 32;
    private static final int PVP_FLAG = 33;
    private static final int REPUTATION = 34;
    private static final int CLAN = 35;
    private static final int ABNORMALS = 36;
    private static final int LAST_KNOWN = ABNORMALS;

    private static final long KNOWN = (~0L << (MASK_BITS - 1 - LAST_KNOWN)) & ((1L << MASK_BITS) - 1);
    private static final int NAME_SIZE_SURPLUS = 2;

    public NpcInfo {
        if ((mask & ~KNOWN) != 0) {
            throw new IllegalArgumentException("NpcInfo mask " + Long.toHexString(mask) + " has unknown components");
        }
        requireBlock(mask, ATTACKABLE, attackable);
        requireBlock(mask, RELATIONS, relations);
        requireText(mask, TITLE, title, "title");
        requireBlock(mask, ID, npcId);
        requireBlock(mask, POSITION, position);
        requireBlock(mask, HEADING, heading);
        requireBlock(mask, VEHICLE_ID, vehicleId);
        requireBlock(mask, ATK_CAST_SPEED, attackCastSpeed);
        requireBlock(mask, SPEED_MULTIPLIER, speedMultipliers);
        requireBlock(mask, EQUIPPED, equipment);
        requireBlock(mask, ALIVE, alive);
        requireBlock(mask, RUNNING, running);
        requireBlock(mask, SWIM_OR_FLY, swimOrFly);
        requireBlock(mask, TEAM, team);
        requireBlock(mask, ENCHANT, enchantEffect);
        requireBlock(mask, FLYING, flying);
        requireBlock(mask, CLONE, cloneObjectId);
        requireBlock(mask, PET_EVOLUTION_ID, petEvolutionId);
        requireBlock(mask, DISPLAY_EFFECT, displayEffect);
        requireBlock(mask, TRANSFORMATION, transformationId);
        requireBlock(mask, CURRENT_HP, currentHp);
        requireBlock(mask, CURRENT_MP, currentMp);
        requireBlock(mask, MAX_HP, maxHp);
        requireBlock(mask, MAX_MP, maxMp);
        requireBlock(mask, SUMMONED, summoned);
        requireBlock(mask, FOLLOW_INFO, followInfo);
        requireText(mask, NAME, name, "name");
        requireBlock(mask, NAME_NPCSTRINGID, nameNpcStringId);
        requireBlock(mask, TITLE_NPCSTRINGID, titleNpcStringId);
        requireBlock(mask, PVP_FLAG, pvpFlag);
        requireBlock(mask, REPUTATION, reputation);
        requireBlock(mask, CLAN, clan);
        requireBlock(mask, ABNORMALS, abnormalVisualEffects);
        if ((visualState != 0) != (showName != null)) {
            throw new IllegalArgumentException("The name flag travels exactly when the visual state is not 0");
        }
        if (abnormalVisualEffects != null) {
            abnormalVisualEffects = List.copyOf(abnormalVisualEffects);
        }
    }

    public static NpcInfo read(ByteBuf body) {
        return Bodies.parse("NpcInfo", body, in -> {
            final NpcInfoBuilder packet =
                    NpcInfo.builder().objectId(in.readIntLE()).spawnAnimation(in.readUnsignedByte());
            final int bits = in.readUnsignedShortLE();
            if (bits != MASK_BITS) {
                throw new PacketDecodeException("NpcInfo announces " + bits + " components, not " + MASK_BITS);
            }
            long mask = 0;
            for (int i = 0; i < MASK_BYTES; i++) {
                mask = (mask << 8) | in.readUnsignedByte();
            }
            if ((mask & ~KNOWN) != 0) {
                throw new PacketDecodeException("NpcInfo mask " + Long.toHexString(mask) + " has unknown components");
            }
            packet.mask(mask);
            in.skipBytes(1);
            if (has(mask, ATTACKABLE)) {
                packet.attackable(in.readByte() != 0);
            }
            if (has(mask, RELATIONS)) {
                packet.relations(in.readLongLE());
            }
            if (has(mask, TITLE)) {
                packet.title(OptionalText.read(in));
            }
            in.skipBytes(2);
            if (has(mask, ID)) {
                packet.npcId(in.readIntLE() - NPC_ID_OFFSET);
            }
            if (has(mask, POSITION)) {
                packet.position(Position.read(in));
            }
            if (has(mask, HEADING)) {
                packet.heading(in.readIntLE());
            }
            if (has(mask, VEHICLE_ID)) {
                packet.vehicleId(in.readIntLE());
            }
            if (has(mask, ATK_CAST_SPEED)) {
                packet.attackCastSpeed(AttackCastSpeed.read(in));
            }
            if (has(mask, SPEED_MULTIPLIER)) {
                packet.speedMultipliers(SpeedMultipliers.read(in));
            }
            if (has(mask, EQUIPPED)) {
                packet.equipment(Equipment.read(in));
            }
            if (has(mask, ALIVE)) {
                packet.alive(in.readByte() != 0);
            }
            if (has(mask, RUNNING)) {
                packet.running(in.readByte() != 0);
            }
            if (has(mask, SWIM_OR_FLY)) {
                packet.swimOrFly((int) in.readUnsignedByte());
            }
            if (has(mask, TEAM)) {
                packet.team((int) in.readUnsignedByte());
            }
            if (has(mask, ENCHANT)) {
                packet.enchantEffect(in.readIntLE());
            }
            if (has(mask, FLYING)) {
                packet.flying(in.readIntLE());
            }
            if (has(mask, CLONE)) {
                packet.cloneObjectId(in.readIntLE());
            }
            if (has(mask, PET_EVOLUTION_ID)) {
                packet.petEvolutionId(in.readIntLE());
            }
            if (has(mask, DISPLAY_EFFECT)) {
                packet.displayEffect(in.readIntLE());
            }
            if (has(mask, TRANSFORMATION)) {
                packet.transformationId(in.readIntLE());
            }
            if (has(mask, CURRENT_HP)) {
                packet.currentHp(in.readLongLE());
            }
            if (has(mask, CURRENT_MP)) {
                packet.currentMp(in.readIntLE());
            }
            if (has(mask, MAX_HP)) {
                packet.maxHp(in.readLongLE());
            }
            if (has(mask, MAX_MP)) {
                packet.maxMp(in.readIntLE());
            }
            if (has(mask, SUMMONED)) {
                packet.summoned((int) in.readUnsignedByte());
            }
            if (has(mask, FOLLOW_INFO)) {
                packet.followInfo(FollowInfo.read(in));
            }
            if (has(mask, NAME)) {
                packet.name(OptionalText.read(in));
            }
            if (has(mask, NAME_NPCSTRINGID)) {
                packet.nameNpcStringId(in.readIntLE());
            }
            if (has(mask, TITLE_NPCSTRINGID)) {
                packet.titleNpcStringId(in.readIntLE());
            }
            if (has(mask, PVP_FLAG)) {
                packet.pvpFlag((int) in.readUnsignedByte());
            }
            if (has(mask, REPUTATION)) {
                packet.reputation(in.readIntLE());
            }
            if (has(mask, CLAN)) {
                packet.clan(Clan.read(in));
            }
            final int visualState = in.readUnsignedByte();
            packet.visualState(visualState);
            if (visualState != 0) {
                packet.showName(in.readByte() != 0);
            }
            if (has(mask, ABNORMALS)) {
                final int count = Bodies.count(in.readUnsignedShortLE(), in, Short.BYTES);
                final List<Integer> effects = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    effects.add(in.readUnsignedShortLE());
                }
                packet.abnormalVisualEffects(effects);
            }
            return packet.build();
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(GameServerOpcode.NPC_INFO.opcode());
        out.writeIntLE(objectId);
        out.writeByte(spawnAnimation);
        out.writeShortLE(MASK_BITS);
        for (int i = MASK_BYTES - 1; i >= 0; i--) {
            out.writeByte((int) (mask >>> (8 * i)));
        }
        final int firstSize = out.writerIndex();
        out.writeByte(0);
        if (attackable != null) {
            out.writeByte(attackable ? 1 : 0);
        }
        if (relations != null) {
            out.writeLongLE(relations);
        }
        if (has(mask, TITLE)) {
            Wire.writeString(out, title);
        }
        out.setByte(firstSize, out.writerIndex() - firstSize - 1);
        final int secondSize = out.writerIndex();
        out.writeShortLE(0);
        if (npcId != null) {
            out.writeIntLE(npcId + NPC_ID_OFFSET);
        }
        if (position != null) {
            position.write(out);
        }
        writeInt(out, heading);
        writeInt(out, vehicleId);
        if (attackCastSpeed != null) {
            attackCastSpeed.write(out);
        }
        if (speedMultipliers != null) {
            speedMultipliers.write(out);
        }
        if (equipment != null) {
            equipment.write(out);
        }
        writeFlag(out, alive);
        writeFlag(out, running);
        writeByte(out, swimOrFly);
        writeByte(out, team);
        writeInt(out, enchantEffect);
        writeInt(out, flying);
        writeInt(out, cloneObjectId);
        writeInt(out, petEvolutionId);
        writeInt(out, displayEffect);
        writeInt(out, transformationId);
        writeLong(out, currentHp);
        writeInt(out, currentMp);
        writeLong(out, maxHp);
        writeInt(out, maxMp);
        writeByte(out, summoned);
        if (followInfo != null) {
            followInfo.write(out);
        }
        if (has(mask, NAME)) {
            Wire.writeString(out, name);
        }
        writeInt(out, nameNpcStringId);
        writeInt(out, titleNpcStringId);
        writeByte(out, pvpFlag);
        writeInt(out, reputation);
        if (clan != null) {
            clan.write(out);
        }
        out.writeByte(visualState);
        writeFlag(out, showName);
        final int surplus = has(mask, NAME) ? NAME_SIZE_SURPLUS : 0;
        out.setShortLE(secondSize, out.writerIndex() - secondSize - Short.BYTES + surplus);
        if (abnormalVisualEffects != null) {
            out.writeShortLE(abnormalVisualEffects.size());
            for (int effect : abnormalVisualEffects) {
                out.writeShortLE(effect);
            }
        }
    }

    private static boolean has(long mask, int component) {
        return (mask & bit(component)) != 0;
    }

    private static long bit(int component) {
        return 1L << (MASK_BITS - 1 - component);
    }

    private static void requireBlock(long mask, int component, Object block) {
        if (has(mask, component) != (block != null)) {
            throw new IllegalArgumentException("NpcInfo component " + component
                    + (block == null ? " is in the mask without its block" : " has a block outside the mask"));
        }
    }

    private static void requireText(long mask, int component, String text, String field) {
        OptionalText.requireNotEmpty(text, field);
        if ((text != null) && !has(mask, component)) {
            throw new IllegalArgumentException("NpcInfo component " + component + " has a block outside the mask");
        }
    }

    private static void writeFlag(ByteBuf out, Boolean value) {
        if (value != null) {
            out.writeByte(value ? 1 : 0);
        }
    }

    private static void writeByte(ByteBuf out, Integer value) {
        if (value != null) {
            out.writeByte(value);
        }
    }

    private static void writeInt(ByteBuf out, Integer value) {
        if (value != null) {
            out.writeIntLE(value);
        }
    }

    private static void writeLong(ByteBuf out, Long value) {
        if (value != null) {
            out.writeLongLE(value);
        }
    }

    @Builder(toBuilder = true)
    public record Position(int x, int y, int z) {
        private static Position read(ByteBuf in) {
            return Position.builder()
                    .x(in.readIntLE())
                    .y(in.readIntLE())
                    .z(in.readIntLE())
                    .build();
        }

        private void write(ByteBuf out) {
            out.writeIntLE(x);
            out.writeIntLE(y);
            out.writeIntLE(z);
        }
    }

    @Builder(toBuilder = true)
    public record AttackCastSpeed(int attackSpeed, int castSpeed) {
        private static AttackCastSpeed read(ByteBuf in) {
            return AttackCastSpeed.builder()
                    .attackSpeed(in.readIntLE())
                    .castSpeed(in.readIntLE())
                    .build();
        }

        private void write(ByteBuf out) {
            out.writeIntLE(attackSpeed);
            out.writeIntLE(castSpeed);
        }
    }

    @Builder(toBuilder = true)
    public record SpeedMultipliers(float movement, float attackSpeed) {
        private static SpeedMultipliers read(ByteBuf in) {
            return SpeedMultipliers.builder()
                    .movement(in.readFloatLE())
                    .attackSpeed(in.readFloatLE())
                    .build();
        }

        private void write(ByteBuf out) {
            out.writeFloatLE(movement);
            out.writeFloatLE(attackSpeed);
        }
    }

    /** @param armorId 0 in every capture; the name is the reference server's guess */
    @Builder(toBuilder = true)
    public record Equipment(int rightHandId, int armorId, int leftHandId) {
        private static Equipment read(ByteBuf in) {
            return Equipment.builder()
                    .rightHandId(in.readIntLE())
                    .armorId(in.readIntLE())
                    .leftHandId(in.readIntLE())
                    .build();
        }

        private void write(ByteBuf out) {
            out.writeIntLE(rightHandId);
            out.writeIntLE(armorId);
            out.writeIntLE(leftHandId);
        }
    }

    @Builder(toBuilder = true)
    public record FollowInfo(int unknown1, int unknown2) {
        private static FollowInfo read(ByteBuf in) {
            return FollowInfo.builder()
                    .unknown1(in.readIntLE())
                    .unknown2(in.readIntLE())
                    .build();
        }

        private void write(ByteBuf out) {
            out.writeIntLE(unknown1);
            out.writeIntLE(unknown2);
        }
    }

    /**
     * @param clanId 0 outside a clan
     * @param allianceId 0 outside an alliance
     */
    @Builder(toBuilder = true)
    public record Clan(int clanId, int crestId, int largeCrestId, int allianceId, int allianceCrestId) {
        private static Clan read(ByteBuf in) {
            return Clan.builder()
                    .clanId(in.readIntLE())
                    .crestId(in.readIntLE())
                    .largeCrestId(in.readIntLE())
                    .allianceId(in.readIntLE())
                    .allianceCrestId(in.readIntLE())
                    .build();
        }

        private void write(ByteBuf out) {
            out.writeIntLE(clanId);
            out.writeIntLE(crestId);
            out.writeIntLE(largeCrestId);
            out.writeIntLE(allianceId);
            out.writeIntLE(allianceCrestId);
        }
    }
}
