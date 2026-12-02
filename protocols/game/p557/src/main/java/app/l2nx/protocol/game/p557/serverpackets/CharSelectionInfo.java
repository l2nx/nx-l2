/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.Bodies;
import app.l2nx.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.Builder;

/**
 * The account's characters in list order: a character's slot is its position here. A slot carries no length, so a
 * reader parses each one whole to reach the next.
 */
@Builder(toBuilder = true)
public record CharSelectionInfo(int maxCharacters, boolean creationBlocked, List<Slot> slots)
        implements GameServerPacket {
    public static final int PAPERDOLL_SLOTS = 60;

    private static final int PLAY_MODE = 1;
    private static final int HEAD_CONSTANT = 2;
    private static final int AFTER_KILLS = 9 * 4;
    private static final int VISUALS_AND_ENCHANTS = (9 * 4) + (5 * 2);
    // Weapon enchant byte, augmentation, transformation and pet, vitality.
    private static final int BEFORE_AVAILABLE = 1 + (3 * 4) + ((5 * 4) + (2 * 8)) + (3 * 4);
    private static final int TAIL = 1 + 4 + 4 + 1 + 4 + 1 + 3 + (4 * 8) + (2 * 4);
    // Two empty strings, the object id and the fixed fields after the login.
    private static final int MIN_SLOT_BYTES = 2 + 4 + 2 + 583;

    public CharSelectionInfo {
        slots = List.copyOf(Objects.requireNonNull(slots, "slots"));
    }

    /**
     * Visual overrides, enchant glow, augmentation, pet and vitality are not carried: write sends none of them.
     *
     * @param playOk1 the session key part the login server handed out
     * @param expPercent the share of the current level's experience, 0 to 1
     * @param paperdollItemIds the item template ids worn, in the client's {@link #PAPERDOLL_SLOTS} paperdoll order
     * @param deleteSeconds 0 for no deletion pending, else the seconds until deletion
     */
    @Builder(toBuilder = true)
    public record Slot(
            String name,
            int objectId,
            String login,
            int playOk1,
            int clanId,
            int sex,
            int race,
            int baseClassId,
            int serverId,
            int x,
            int y,
            int z,
            double currentHp,
            double currentMp,
            long sp,
            long exp,
            double expPercent,
            int level,
            int reputation,
            int pkKills,
            int pvpKills,
            List<Integer> paperdollItemIds,
            int hairStyle,
            int hairColor,
            int face,
            double maxHp,
            double maxMp,
            int deleteSeconds,
            int classId,
            boolean lastPlayed,
            boolean available,
            boolean noblesse,
            boolean hero) {
        private static final int HERO = 2;

        public Slot {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(login, "login");
            paperdollItemIds = List.copyOf(Objects.requireNonNull(paperdollItemIds, "paperdollItemIds"));
            if (paperdollItemIds.size() != PAPERDOLL_SLOTS) {
                throw new IllegalArgumentException(
                        "A paperdoll has " + PAPERDOLL_SLOTS + " slots, not " + paperdollItemIds.size());
            }
        }
    }

    public static CharSelectionInfo read(ByteBuf body) {
        return Bodies.parse("CharSelectionInfo", body, in -> {
            final int count = in.readIntLE();
            final int maxCharacters = in.readIntLE();
            final boolean creationBlocked = in.readByte() != 0;
            in.skipBytes(1 + 4 + 1 + 1);
            final List<Slot> slots = new ArrayList<>(Bodies.count(count, in, MIN_SLOT_BYTES));
            for (int i = 0; i < count; i++) {
                slots.add(readSlot(in));
            }
            return builder()
                    .maxCharacters(maxCharacters)
                    .creationBlocked(creationBlocked)
                    .slots(slots)
                    .build();
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(GameServerOpcode.CHARACTER_SELECTION_INFO.opcode());
        out.writeIntLE(slots.size());
        out.writeIntLE(maxCharacters);
        out.writeByte(creationBlocked ? 1 : 0);
        out.writeByte(PLAY_MODE);
        out.writeIntLE(HEAD_CONSTANT);
        out.writeZero(2);
        for (Slot slot : slots) {
            writeSlot(out, slot);
        }
    }

    private static void writeSlot(ByteBuf out, Slot slot) {
        Wire.writeString(out, slot.name());
        out.writeIntLE(slot.objectId());
        Wire.writeString(out, slot.login());
        out.writeIntLE(slot.playOk1());
        out.writeIntLE(slot.clanId());
        out.writeIntLE(0);
        out.writeIntLE(slot.sex());
        out.writeIntLE(slot.race());
        out.writeIntLE(slot.baseClassId());
        out.writeIntLE(slot.serverId());
        out.writeIntLE(slot.x());
        out.writeIntLE(slot.y());
        out.writeIntLE(slot.z());
        out.writeDoubleLE(slot.currentHp());
        out.writeDoubleLE(slot.currentMp());
        out.writeLongLE(slot.sp());
        out.writeLongLE(slot.exp());
        out.writeDoubleLE(slot.expPercent());
        out.writeIntLE(slot.level());
        out.writeIntLE(slot.reputation());
        out.writeIntLE(slot.pkKills());
        out.writeIntLE(slot.pvpKills());
        out.writeZero(AFTER_KILLS);
        for (int itemId : slot.paperdollItemIds()) {
            out.writeIntLE(itemId);
        }
        out.writeZero(VISUALS_AND_ENCHANTS);
        out.writeIntLE(slot.hairStyle());
        out.writeIntLE(slot.hairColor());
        out.writeIntLE(slot.face());
        out.writeDoubleLE(slot.maxHp());
        out.writeDoubleLE(slot.maxMp());
        out.writeIntLE(slot.deleteSeconds());
        out.writeIntLE(slot.classId());
        out.writeIntLE(slot.lastPlayed() ? 1 : 0);
        out.writeZero(BEFORE_AVAILABLE);
        out.writeIntLE(slot.available() ? 1 : 0);
        out.writeByte(slot.noblesse() ? 1 : 0);
        out.writeByte(slot.hero() ? Slot.HERO : 0);
        out.writeZero(TAIL);
    }

    private static Slot readSlot(ByteBuf in) {
        final Slot.SlotBuilder slot = Slot.builder()
                .name(Wire.readString(in))
                .objectId(in.readIntLE())
                .login(Wire.readString(in))
                .playOk1(in.readIntLE())
                .clanId(in.readIntLE());
        in.skipBytes(4);
        slot.sex(in.readIntLE())
                .race(in.readIntLE())
                .baseClassId(in.readIntLE())
                .serverId(in.readIntLE())
                .x(in.readIntLE())
                .y(in.readIntLE())
                .z(in.readIntLE())
                .currentHp(in.readDoubleLE())
                .currentMp(in.readDoubleLE())
                .sp(in.readLongLE())
                .exp(in.readLongLE())
                .expPercent(in.readDoubleLE())
                .level(in.readIntLE())
                .reputation(in.readIntLE())
                .pkKills(in.readIntLE())
                .pvpKills(in.readIntLE());
        in.skipBytes(AFTER_KILLS);
        final List<Integer> paperdoll = new ArrayList<>(PAPERDOLL_SLOTS);
        for (int i = 0; i < PAPERDOLL_SLOTS; i++) {
            paperdoll.add(in.readIntLE());
        }
        in.skipBytes(VISUALS_AND_ENCHANTS);
        slot.paperdollItemIds(paperdoll)
                .hairStyle(in.readIntLE())
                .hairColor(in.readIntLE())
                .face(in.readIntLE())
                .maxHp(in.readDoubleLE())
                .maxMp(in.readDoubleLE())
                .deleteSeconds(in.readIntLE())
                .classId(in.readIntLE())
                .lastPlayed(in.readIntLE() != 0);
        in.skipBytes(BEFORE_AVAILABLE);
        slot.available(in.readIntLE() != 0).noblesse(in.readByte() != 0).hero(in.readByte() != 0);
        in.skipBytes(TAIL);
        return slot.build();
    }
}
