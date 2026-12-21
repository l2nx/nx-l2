/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.ToIntFunction;
import lombok.Builder;

/**
 * The account's characters in list order: a character's slot is its position here. The record of l2-protocol leaves out
 * the enchants, the augmentation, the vitality, the last access and the second hair colour.
 */
@Builder(toBuilder = true)
public record SCharacterSelectionInfo(int maxCharacters, boolean creationBlocked, List<Slot> slots)
        implements WirePacket {
    public static final int PAPERDOLL_SLOTS = 60;
    /** Chest, legs, head, gloves and feet. */
    public static final int ENCHANTED_ARMOR = 5;

    private static final int PLAY_MODE = 1;
    private static final int HEAD_CONSTANT = 2;
    private static final int HERO = 2;
    private static final int AFTER_KILLS = 9 * 4;
    private static final int VISUAL_ITEMS = 9 * 4;
    // The third augmentation option, the transformation and the pet: four numbers, then its HP and MP.
    private static final int BEFORE_VITALITY = 4 + 4 + (4 * 4) + (2 * 8);
    private static final int TAIL = 1 + 3 + (4 * 8) + (2 * 4);
    // Two empty strings, the object id and the fixed fields after the login.
    private static final int MIN_SLOT_BYTES = 2 + 4 + 2 + 583;

    public SCharacterSelectionInfo {
        slots = List.copyOf(slots);
    }

    /**
     * @param playOk1 the session key part the login server handed out
     * @param expPercent the share of the current level's experience, 0 to 1
     * @param reputation signed: negative is the player-kill penalty
     * @param paperdollItemIds the item template ids worn, in the client's {@link #PAPERDOLL_SLOTS} paperdoll order
     * @param enchants of the {@link #ENCHANTED_ARMOR} pieces
     * @param deleteSeconds 0 for no deletion pending, else the seconds until deletion
     * @param drawnHairColor the hair colour plus 1 on the server that plays High Five content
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
            List<Integer> enchants,
            int hairStyle,
            int hairColor,
            int face,
            double maxHp,
            double maxMp,
            int deleteSeconds,
            int classId,
            boolean lastPlayed,
            int weaponEnchant,
            int augmentationOption1,
            int augmentationOption2,
            int vitalityPoints,
            boolean available,
            boolean noblesse,
            boolean hero,
            boolean hairAccessoryShown,
            int lastAccessSeconds,
            int drawnHairColor) {
        public Slot {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(login, "login");
            paperdollItemIds = sized(paperdollItemIds, PAPERDOLL_SLOTS);
            enchants = sized(enchants, ENCHANTED_ARMOR);
        }

        private static List<Integer> sized(List<Integer> values, int size) {
            if (values.size() != size) {
                throw new IllegalArgumentException("Expected " + size + " values, not " + values.size());
            }
            return List.copyOf(values);
        }
    }

    public static SCharacterSelectionInfo read(ByteBuf body) {
        return Bodies.parse("SCharacterSelectionInfo", body, in -> {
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
        out.writeByte(0x09);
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
        out.writeZero(4);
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
        slot.paperdollItemIds().forEach(out::writeIntLE);
        out.writeZero(VISUAL_ITEMS);
        slot.enchants().forEach(out::writeShortLE);
        out.writeIntLE(slot.hairStyle());
        out.writeIntLE(slot.hairColor());
        out.writeIntLE(slot.face());
        out.writeDoubleLE(slot.maxHp());
        out.writeDoubleLE(slot.maxMp());
        out.writeIntLE(slot.deleteSeconds());
        out.writeIntLE(slot.classId());
        out.writeIntLE(slot.lastPlayed() ? 1 : 0);
        out.writeByte(slot.weaponEnchant());
        out.writeIntLE(slot.augmentationOption1());
        out.writeIntLE(slot.augmentationOption2());
        out.writeZero(BEFORE_VITALITY);
        out.writeIntLE(slot.vitalityPoints());
        out.writeZero(8);
        out.writeIntLE(slot.available() ? 1 : 0);
        out.writeByte(slot.noblesse() ? 1 : 0);
        out.writeByte(slot.hero() ? HERO : 0);
        out.writeByte(slot.hairAccessoryShown() ? 1 : 0);
        out.writeZero(4);
        out.writeIntLE(slot.lastAccessSeconds());
        out.writeZero(1);
        out.writeIntLE(slot.drawnHairColor());
        out.writeZero(TAIL);
    }

    private static Slot readSlot(ByteBuf in) {
        final Slot.SlotBuilder slot = Slot.builder();
        slot.name(Wire.readString(in))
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
        slot.paperdollItemIds(readList(in, PAPERDOLL_SLOTS, ByteBuf::readIntLE));
        in.skipBytes(VISUAL_ITEMS);
        slot.enchants(readList(in, ENCHANTED_ARMOR, ByteBuf::readUnsignedShortLE))
                .hairStyle(in.readIntLE())
                .hairColor(in.readIntLE())
                .face(in.readIntLE())
                .maxHp(in.readDoubleLE())
                .maxMp(in.readDoubleLE())
                .deleteSeconds(in.readIntLE())
                .classId(in.readIntLE())
                .lastPlayed(in.readIntLE() != 0)
                .weaponEnchant(in.readUnsignedByte())
                .augmentationOption1(in.readIntLE())
                .augmentationOption2(in.readIntLE());
        in.skipBytes(BEFORE_VITALITY);
        slot.vitalityPoints(in.readIntLE());
        in.skipBytes(8);
        slot.available(in.readIntLE() != 0)
                .noblesse(in.readByte() != 0)
                .hero(in.readByte() != 0)
                .hairAccessoryShown(in.readByte() != 0);
        in.skipBytes(4);
        slot.lastAccessSeconds(in.readIntLE());
        in.skipBytes(1);
        slot.drawnHairColor(in.readIntLE());
        in.skipBytes(TAIL);
        return slot.build();
    }

    private static List<Integer> readList(ByteBuf in, int count, ToIntFunction<ByteBuf> element) {
        final List<Integer> values = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            values.add(element.applyAsInt(in));
        }
        return values;
    }
}
