/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/**
 * An NPC, a monster or a trap in sight, whole each time. The record of l2-protocol cannot say in its mask that the state and
 * the name flag follow, as the recorded frames of High Five content do. A value the client takes for granted is left out: no name,
 * an empty hand, no crest.
 *
 * @param name {@code null} when the client knows it by the template
 * @param title {@code null} for none, or when the client knows it
 * @param waterOrFlight 1 in water, 2 in flight, else 0
 * @param team 1 blue, 2 red, else 0
 * @param clan {@code null} without one
 * @param nameShown without it the client draws no name at all, its own neither
 */
@Builder(toBuilder = true)
public record SNpcInfo(
        int objectId,
        boolean summoned,
        boolean attackable,
        String title,
        int npcId,
        int x,
        int y,
        int z,
        int heading,
        int attackSpeed,
        int castSpeed,
        double movementMultiplier,
        double attackSpeedMultiplier,
        int rightHandItemId,
        int leftHandItemId,
        int chestItemId,
        boolean dead,
        boolean running,
        int waterOrFlight,
        int team,
        int weaponEnchant,
        int petForm,
        int displayEffect,
        long hp,
        int mp,
        long maxHp,
        int maxMp,
        String name,
        int pvpFlag,
        int reputation,
        Clan clan,
        boolean inCombat,
        boolean targetable,
        boolean nameShown,
        List<Integer> visualEffectIds)
        implements WirePacket {
    private static final int NPC_ID_OFFSET = 1_000_000;
    private static final int MASK_BITS = 40;
    private static final int MASK_BYTES = MASK_BITS / 8;
    static final int SUMMON_ANIMATION = 2;
    private static final int IN_FLIGHT = 2;

    private static final int IN_COMBAT = 1;
    private static final int DEAD = 2;
    private static final int TARGETABLE = 4;
    private static final int NAMED = 8;

    /** The bits of every recorded frame; four of them stand for no bytes. */
    private static final long ALWAYS = mask(0x00, 0x01, 0x02, 0x04, 0x05, 0x07, 0x08, 0x0A, 0x0B, 0x0C, 0x0D, 0x13)
            | mask(0x14, 0x15, 0x18, 0x19, 0x1A, 0x1B, 0x24, 0x25, 0x26);

    private static final long NAME = mask(0x03);
    private static final long TITLE = mask(0x1E);
    private static final long HANDS = mask(0x09);
    private static final long WATER_OR_FLIGHT = mask(0x0E);
    private static final long TEAM = mask(0x0F);
    private static final long WEAPON_ENCHANT = mask(0x10);
    private static final long FLIGHT = mask(0x11);
    private static final long DISPLAY_EFFECT = mask(0x16);
    private static final long PVP_FLAG = mask(0x21);
    private static final long REPUTATION = mask(0x22);
    private static final long CLAN = mask(0x23);

    public SNpcInfo {
        visualEffectIds = List.copyOf(visualEffectIds);
    }

    /** Zero for what the clan has not. */
    @Builder(toBuilder = true)
    public record Clan(int clanId, int crestId, int largeCrestId, int allianceId, int allianceCrestId) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x0C);
        writeWithArrival(out, summoned ? SUMMON_ANIMATION : 0);
    }

    /** All behind the opcode; a summon has the same in a packet of its own. */
    void writeWithArrival(ByteBuf out, int arrival) {
        final long mask = mask();
        out.writeIntLE(objectId);
        out.writeByte(arrival);
        out.writeShortLE(MASK_BITS);
        for (int i = MASK_BYTES - 1; i >= 0; i--) {
            out.writeByte((int) (mask >>> (8 * i)));
        }
        final int head = out.writerIndex();
        out.writeZero(1);
        out.writeByte(attackable ? 1 : 0);
        out.writeLongLE(0); // relations
        if (title != null) {
            Wire.writeString(out, title);
        }
        out.setByte(head, out.writerIndex() - head - 1);
        final int body = out.writerIndex();
        out.writeZero(Short.BYTES);
        writeBody(out);
        // The size counts the end of a name twice.
        final int surplus = name == null ? 0 : Character.BYTES;
        out.setShortLE(body, out.writerIndex() - body - Short.BYTES + surplus);
        out.writeShortLE(visualEffectIds.size());
        visualEffectIds.forEach(out::writeShortLE);
    }

    private void writeBody(ByteBuf out) {
        out.writeIntLE(npcId + NPC_ID_OFFSET);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
        out.writeIntLE(heading);
        out.writeIntLE(attackSpeed);
        out.writeIntLE(castSpeed);
        out.writeFloatLE((float) movementMultiplier);
        out.writeFloatLE((float) attackSpeedMultiplier);
        if (hasHands()) {
            out.writeIntLE(rightHandItemId);
            out.writeIntLE(chestItemId);
            out.writeIntLE(leftHandItemId);
        }
        out.writeByte(dead ? 0 : 1);
        out.writeByte(running ? 1 : 0);
        if (waterOrFlight != 0) {
            out.writeByte(waterOrFlight);
        }
        if (team != 0) {
            out.writeByte(team);
        }
        writeUnlessZero(out, weaponEnchant);
        writeUnlessZero(out, waterOrFlight == IN_FLIGHT ? 1 : 0);
        out.writeIntLE(petForm);
        writeUnlessZero(out, displayEffect);
        out.writeLongLE(hp);
        out.writeIntLE(mp);
        out.writeLongLE(maxHp);
        out.writeIntLE(maxMp);
        if (name != null) {
            Wire.writeString(out, name);
        }
        if (pvpFlag != 0) {
            out.writeByte(pvpFlag);
        }
        writeUnlessZero(out, reputation);
        if (clan != null) {
            out.writeIntLE(clan.clanId());
            out.writeIntLE(clan.crestId());
            out.writeIntLE(clan.largeCrestId());
            out.writeIntLE(clan.allianceId());
            out.writeIntLE(clan.allianceCrestId());
        }
        out.writeByte((inCombat ? IN_COMBAT : 0)
                | (dead ? DEAD : 0)
                | (targetable ? TARGETABLE : 0)
                | (nameShown ? NAMED : 0));
        out.writeByte(nameShown ? 1 : 0);
    }

    private long mask() {
        return ALWAYS
                | bitsIf(name != null, NAME)
                | bitsIf(title != null, TITLE)
                | bitsIf(hasHands(), HANDS)
                | bitsIf(waterOrFlight != 0, WATER_OR_FLIGHT)
                | bitsIf(team != 0, TEAM)
                | bitsIf(weaponEnchant != 0, WEAPON_ENCHANT)
                | bitsIf(waterOrFlight == IN_FLIGHT, FLIGHT)
                | bitsIf(displayEffect != 0, DISPLAY_EFFECT)
                | bitsIf(pvpFlag != 0, PVP_FLAG)
                | bitsIf(reputation != 0, REPUTATION)
                | bitsIf(clan != null, CLAN);
    }

    private boolean hasHands() {
        return (rightHandItemId != 0) || (leftHandItemId != 0) || (chestItemId != 0);
    }

    private static long bitsIf(boolean present, long bits) {
        return present ? bits : 0;
    }

    private static long mask(int... components) {
        long mask = 0;
        for (int component : components) {
            mask |= 1L << (MASK_BITS - 1 - component);
        }
        return mask;
    }

    private static void writeUnlessZero(ByteBuf out, int value) {
        if (value != 0) {
            out.writeIntLE(value);
        }
    }
}
