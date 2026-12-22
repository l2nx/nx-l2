/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Objects;
import lombok.Builder;

/**
 * Another character in sight. The record of l2-protocol leaves out the equipment, the speeds and the looks. HP and MP are not
 * fields: the frame is shared by everybody who sees the character, and a stranger must not read them from it.
 *
 * @param wornItemIds under, head, right hand, left hand, gloves, chest, legs, feet, cloak, two-hand, hair, second hair
 * @param augmentations of the right hand, left hand, two-hand, hair, second hair and cloak
 * @param reputation signed: negative is the player-kill penalty
 * @param speeds before the multiplier
 * @param title {@code null} for none
 * @param waterOrFlight 1 in water, 2 in flight, else 0
 * @param mountNpcId as the client counts it, 0 for none
 * @param vehicleId object id of the boat or airship ridden, 0 for none
 * @param classLevel the number of class transfers
 */
@Builder(toBuilder = true)
public record SExCharInfo(
        int objectId,
        int race,
        int sex,
        int baseClassId,
        List<Integer> wornItemIds,
        List<Augmentation> augmentations,
        int pvpFlag,
        int reputation,
        int castSpeed,
        int attackSpeed,
        Speeds speeds,
        double movementMultiplier,
        double attackSpeedMultiplier,
        double collisionRadius,
        double collisionHeight,
        int hairStyle,
        int hairColor,
        int face,
        String title,
        int clanId,
        int clanCrestId,
        int allianceId,
        int allianceCrestId,
        boolean standing,
        boolean running,
        boolean inCombat,
        int mountType,
        int privateStoreType,
        List<Integer> cubicIds,
        boolean inPartyRoom,
        int waterOrFlight,
        int recommendations,
        int mountNpcId,
        int classId,
        int weaponEnchant,
        int team,
        int largeClanCrestId,
        boolean noblesse,
        boolean hero,
        boolean fishing,
        int baitX,
        int baitY,
        int baitZ,
        int nameColor,
        int heading,
        int socialClass,
        int pledgeType,
        int titleColor,
        int cursedWeaponLevel,
        int clanReputation,
        int transformationId,
        int agathionId,
        List<Integer> visualEffectIds,
        boolean hairAccessoryShown,
        int x,
        int y,
        int z,
        int vehicleId,
        String name,
        boolean dead,
        int classLevel)
        implements WirePacket {
    public static final int WORN_ITEMS = 12;
    public static final int AUGMENTED_ITEMS = 6;

    private static final int SIZE = 2;
    private static final int AUGMENTATION_OPTIONS = 3;
    private static final int VISUAL_ITEMS = 10;
    private static final int HERO = 2;
    private static final int HP_AND_MP_WITH_MAXIMUM = 4;
    private static final int FULL_BAR = 1;

    public SExCharInfo {
        wornItemIds = sized(wornItemIds, WORN_ITEMS);
        augmentations = sized(augmentations, AUGMENTED_ITEMS);
        cubicIds = List.copyOf(cubicIds);
        visualEffectIds = List.copyOf(visualEffectIds);
        Objects.requireNonNull(name, "name");
    }

    @Builder(toBuilder = true)
    public record Augmentation(int option1, int option2) {
        public static final Augmentation NONE = builder().build();
    }

    @Builder(toBuilder = true)
    public record Speeds(int run, int walk, int swimRun, int swimWalk, int flyRun, int flyWalk) {
        private void write(ByteBuf out) {
            out.writeIntLE(run);
            out.writeIntLE(walk);
            out.writeIntLE(swimRun);
            out.writeIntLE(swimWalk);
            // Flying on a mount, then flying itself.
            for (int i = 0; i < 2; i++) {
                out.writeIntLE(flyRun);
                out.writeIntLE(flyWalk);
            }
        }
    }

    private static <T> List<T> sized(List<T> values, int size) {
        if (values.size() != size) {
            throw new IllegalArgumentException("Expected " + size + " values, not " + values.size());
        }
        return List.copyOf(values);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x257);
        final int looks = out.writerIndex();
        out.writeZero(SIZE);
        writeLooks(out);
        out.setShortLE(looks, out.writerIndex() - looks);
        final int place = out.writerIndex();
        out.writeZero(SIZE);
        writePlace(out);
        out.setShortLE(place, out.writerIndex() - place);
    }

    private void writeLooks(ByteBuf out) {
        out.writeIntLE(objectId);
        out.writeShortLE(race);
        out.writeByte(sex);
        out.writeIntLE(baseClassId);
        out.writeShortLE(SIZE + (4 * WORN_ITEMS));
        wornItemIds.forEach(out::writeIntLE);
        for (Augmentation augmentation : augmentations) {
            out.writeShortLE(SIZE + (4 * AUGMENTATION_OPTIONS));
            out.writeIntLE(augmentation.option1());
            out.writeIntLE(augmentation.option2());
            out.writeZero(4);
        }
        out.writeZero(1);
        out.writeShortLE(SIZE + (4 * VISUAL_ITEMS));
        out.writeZero(4 * VISUAL_ITEMS);
        out.writeByte(pvpFlag);
        out.writeIntLE(reputation);
        out.writeIntLE(castSpeed);
        out.writeIntLE(attackSpeed);
        speeds.write(out);
        out.writeFloatLE((float) movementMultiplier);
        out.writeFloatLE((float) attackSpeedMultiplier);
        out.writeFloatLE((float) collisionRadius);
        out.writeFloatLE((float) collisionHeight);
        out.writeIntLE(hairStyle);
        out.writeIntLE(hairColor);
        out.writeIntLE(face);
        Wire.writeSizedString(out, title == null ? "" : title);
        out.writeIntLE(clanId);
        out.writeIntLE(clanCrestId);
        out.writeIntLE(allianceId);
        out.writeIntLE(allianceCrestId);
        out.writeByte(standing ? 1 : 0);
        out.writeByte(running ? 1 : 0);
        out.writeByte(inCombat ? 1 : 0);
        out.writeByte(mountType);
        out.writeByte(privateStoreType);
        writeIds(out, cubicIds);
        out.writeByte(inPartyRoom ? 1 : 0);
        out.writeByte(waterOrFlight);
        out.writeShortLE(recommendations);
        out.writeIntLE(mountNpcId);
        out.writeIntLE(classId);
        out.writeZero(4);
        out.writeByte(weaponEnchant);
        out.writeZero(3);
        out.writeByte(team);
        out.writeIntLE(largeClanCrestId);
        out.writeByte(noblesse ? 1 : 0);
        out.writeByte(hero ? HERO : 0);
        out.writeByte(fishing ? 1 : 0);
        out.writeIntLE(baitX);
        out.writeIntLE(baitY);
        out.writeIntLE(baitZ);
        out.writeIntLE(nameColor);
        out.writeIntLE(heading);
        out.writeByte(socialClass);
        out.writeShortLE(pledgeType);
        out.writeIntLE(titleColor);
        out.writeByte(cursedWeaponLevel);
        out.writeIntLE(clanReputation);
        out.writeIntLE(transformationId);
        out.writeIntLE(agathionId);
        out.writeZero(1);
        out.writeZero(4);
        for (int i = 0; i < HP_AND_MP_WITH_MAXIMUM; i++) {
            out.writeIntLE(FULL_BAR);
        }
        out.writeZero(1);
        writeIds(out, visualEffectIds);
        out.writeZero(1);
        out.writeByte(hairAccessoryShown ? 1 : 0);
        out.writeZero(1 + (3 * 4) + 2);
        out.writeIntLE(classId);
        out.writeIntLE(hairColor + 1);
        out.writeZero(8);
    }

    private void writePlace(ByteBuf out) {
        out.writeZero(2);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
        out.writeIntLE(vehicleId);
        Wire.writeSizedString(out, name);
        out.writeByte(dead ? 1 : 0);
        out.writeByte(classLevel + 1);
        out.writeZero(2 * 4);
    }

    private static void writeIds(ByteBuf out, List<Integer> ids) {
        out.writeIntLE(ids.size());
        ids.forEach(out::writeShortLE);
    }
}
