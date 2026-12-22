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
 * The own pet or servitor with its window.
 *
 * @param feed the food of a pet, the time a servitor has left
 * @param form which model of its kind the pet has; the window has no actions for one it does not know
 */
@Builder(toBuilder = true)
public record SPetInfo(
        boolean pet,
        int objectId,
        int npcId,
        int x,
        int y,
        int z,
        int heading,
        Speeds speeds,
        double collisionRadius,
        double collisionHeight,
        int weaponItemId,
        int armourItemId,
        boolean appears,
        boolean summoned,
        String name,
        String title,
        int pvpFlag,
        int reputation,
        int feed,
        int maxFeed,
        int hp,
        int maxHp,
        int mp,
        int maxMp,
        long sp,
        int level,
        long exp,
        long levelExp,
        long nextLevelExp,
        int load,
        int maxLoad,
        Combat combat,
        int team,
        int soulshotsPerHit,
        int spiritshotsPerHit,
        int form,
        List<Integer> visualEffectIds,
        boolean running,
        boolean inCombat,
        boolean dead,
        boolean mountable)
        implements WirePacket {
    static final int SERVITOR = 1;
    static final int PET = 2;

    private static final int NPC_ID_OFFSET = 1_000_000;
    private static final int NO_CLIENT_STRING = -1;
    private static final int CHANGED = 1;

    private static final int ALWAYS = 0x02;
    private static final int RUNNING = 0x04;
    private static final int IN_COMBAT = 0x08;
    private static final int DEAD = 0x10;
    private static final int MOUNTABLE = 0x20;

    public SPetInfo {
        visualEffectIds = List.copyOf(visualEffectIds);
    }

    /** The speeds of movement are without the multiplier; those of flight are zero for one that walks. */
    @Builder(toBuilder = true)
    public record Speeds(
            int run,
            int walk,
            int swimRun,
            int swimWalk,
            int flyRun,
            int flyWalk,
            double movementMultiplier,
            double attackMultiplier,
            int attack,
            int cast) {}

    @Builder(toBuilder = true)
    public record Combat(
            int physicalAttack,
            int physicalDefence,
            int accuracy,
            int evasion,
            int criticalRate,
            int magicAttack,
            int magicDefence,
            int magicCriticalRate,
            int movementSpeed) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xB2);
        out.writeByte(pet ? PET : SERVITOR);
        out.writeIntLE(objectId);
        out.writeIntLE(npcId + NPC_ID_OFFSET);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
        out.writeIntLE(heading);
        writeSpeeds(out);
        out.writeDoubleLE(collisionRadius);
        out.writeDoubleLE(collisionHeight);
        out.writeIntLE(weaponItemId);
        out.writeIntLE(armourItemId);
        out.writeZero(4); // left hand
        out.writeByte(dead ? 0 : summoned ? SNpcInfo.SUMMON_ANIMATION : appears ? 0 : CHANGED);
        out.writeIntLE(NO_CLIENT_STRING);
        Wire.writeString(out, name);
        out.writeIntLE(NO_CLIENT_STRING);
        Wire.writeString(out, title);
        out.writeByte(pvpFlag);
        out.writeIntLE(reputation);
        out.writeIntLE(feed);
        out.writeIntLE(maxFeed);
        out.writeIntLE(hp);
        out.writeIntLE(maxHp);
        out.writeIntLE(mp);
        out.writeIntLE(maxMp);
        out.writeLongLE(sp);
        out.writeShortLE(level);
        out.writeLongLE(exp);
        out.writeLongLE(levelExp);
        out.writeLongLE(nextLevelExp);
        out.writeIntLE(load);
        out.writeIntLE(maxLoad);
        writeCombat(out);
        out.writeZero(1);
        out.writeByte(team);
        out.writeByte(soulshotsPerHit);
        out.writeByte(spiritshotsPerHit);
        out.writeIntLE(form);
        // The transformation, and the points of a summoner, used and at most.
        out.writeZero(4 + 1 + 1);
        out.writeShortLE(visualEffectIds.size());
        visualEffectIds.forEach(out::writeShortLE);
        out.writeByte(state());
        // The kind and the level of an evolved pet, which High Five has not.
        out.writeZero(4 + 4);
        out.writeIntLE(pet ? -1 : 0);
        out.writeZero(4 + 4);
    }

    private void writeSpeeds(ByteBuf out) {
        out.writeIntLE(speeds.cast());
        out.writeIntLE(speeds.attack());
        out.writeShortLE(speeds.run());
        out.writeShortLE(speeds.walk());
        out.writeShortLE(speeds.swimRun());
        out.writeShortLE(speeds.swimWalk());
        for (int i = 0; i < 2; i++) {
            out.writeShortLE(speeds.flyRun());
            out.writeShortLE(speeds.flyWalk());
        }
        out.writeDoubleLE(speeds.movementMultiplier());
        out.writeDoubleLE(speeds.attackMultiplier());
    }

    private void writeCombat(ByteBuf out) {
        out.writeIntLE(combat.physicalAttack());
        out.writeIntLE(combat.physicalDefence());
        out.writeIntLE(combat.accuracy());
        out.writeIntLE(combat.evasion());
        out.writeIntLE(combat.criticalRate());
        out.writeIntLE(combat.magicAttack());
        out.writeIntLE(combat.magicDefence());
        out.writeZero(4 + 4); // accuracy and evasion of magic
        out.writeIntLE(combat.magicCriticalRate());
        out.writeIntLE(combat.movementSpeed());
        out.writeIntLE(speeds.attack());
        out.writeIntLE(speeds.cast());
    }

    private int state() {
        return ALWAYS
                | (running || summoned ? RUNNING : 0)
                | (inCombat ? IN_COMBAT : 0)
                | (dead ? DEAD : 0)
                | (mountable ? MOUNTABLE : 0);
    }
}
