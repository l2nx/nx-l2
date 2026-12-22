/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import static app.l2nx.highfive.repository.LegacyValues.zeroIfNull;

import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.replication.view.OwnSummonShown;
import app.l2nx.highfive.world.view.CombatStatsView;
import app.l2nx.highfive.world.view.NpcLooksView;
import app.l2nx.highfive.world.view.SpeedView;
import app.l2nx.highfive.world.view.SummonStateView;
import app.l2nx.highfive.world.view.VitalsView;
import app.l2nx.network.codec.PacketWriter;
import lombok.RequiredArgsConstructor;

/** The window of a pet or a servitor, with the creature itself. */
@RequiredArgsConstructor
public class PetInfo extends ServerPacket {
    private static final int SERVITOR = 1;
    private static final int PET = 2;
    private static final int NO_CLIENT_STRING = -1;

    private final OwnSummonShown summon;

    static int kind(boolean pet) {
        return pet ? PET : SERVITOR;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        final NpcLooksView looks = summon.looks();
        final SpeedView speed = summon.speed();
        final SummonStateView state = summon.state();
        ServerPackets.PET_INFO.writeId(this, buffer);
        buffer.writeInt(kind(summon.pet()));
        buffer.writeInt(summon.handle());
        buffer.writeInt(looks.displayId() + NpcInfo.NPC_ID_OFFSET);
        buffer.writeInt(0); // attackable
        buffer.writeInt(summon.place().x());
        buffer.writeInt(summon.place().y());
        buffer.writeInt(summon.place().z());
        buffer.writeInt(summon.place().heading());
        buffer.writeInt(0);
        NpcInfo.writeSpeed(speed, buffer);
        buffer.writeDouble(looks.collisionRadius());
        buffer.writeDouble(looks.collisionHeight());
        buffer.writeInt(zeroIfNull(looks.rightHand()));
        buffer.writeInt(zeroIfNull(looks.chest()));
        buffer.writeInt(zeroIfNull(looks.leftHand()));
        buffer.writeByte(1); // the name of the owner is shown
        buffer.writeByte(speed.running());
        buffer.writeByte(summon.activity().inCombat());
        buffer.writeByte(summon.vitals().looksDead());
        buffer.writeByte(NpcInfo.arrival(looks, summon.appears()));
        buffer.writeInt(NO_CLIENT_STRING);
        buffer.writeString(looks.name());
        buffer.writeInt(NO_CLIENT_STRING);
        buffer.writeString(looks.title());
        buffer.writeInt(1);
        buffer.writeInt(looks.pvpFlag());
        buffer.writeInt(looks.karma());
        writeFeedAndVitals(summon, buffer);
        buffer.writeInt((int) state.sp());
        buffer.writeInt(state.level());
        writeExperience(state, buffer);
        buffer.writeInt(state.load());
        buffer.writeInt(state.maxLoad());
        writeCombatStats(buffer);
        buffer.writeInt(looks.visualEffects());
        buffer.writeShort(state.mountable());
        buffer.writeByte(NpcInfo.medium(speed));
        buffer.writeShort(0);
        buffer.writeByte(looks.team().getId());
        buffer.writeInt(state.soulshotsPerHit());
        buffer.writeInt(state.spiritshotsPerHit());
        buffer.writeInt(looks.colorEffect());
        buffer.writeInt(looks.specialVisualEffects());
    }

    static void writeFeedAndVitals(OwnSummonShown summon, PacketWriter buffer) {
        final VitalsView vitals = summon.vitals();
        buffer.writeInt(summon.state().feed());
        buffer.writeInt(summon.state().maxFeed());
        buffer.writeInt((int) vitals.hp());
        buffer.writeInt(vitals.maxHp());
        buffer.writeInt((int) vitals.mp());
        buffer.writeInt(vitals.maxMp());
    }

    static void writeExperience(SummonStateView state, PacketWriter buffer) {
        buffer.writeLong(state.exp());
        buffer.writeLong(state.levelExp());
        buffer.writeLong(state.nextLevelExp());
    }

    private void writeCombatStats(PacketWriter buffer) {
        final CombatStatsView stats = summon.combatStats();
        final SpeedView speed = summon.speed();
        buffer.writeInt((int) stats.physicalAttack());
        buffer.writeInt((int) stats.physicalDefence());
        buffer.writeInt((int) stats.magicAttack());
        buffer.writeInt((int) stats.magicDefence());
        buffer.writeInt(stats.accuracy());
        buffer.writeInt(stats.evasion());
        buffer.writeInt(stats.criticalRate());
        buffer.writeInt((int) Math.round(current(speed) * speed.movementMultiplier()));
        buffer.writeInt(speed.attackSpeed());
        buffer.writeInt(speed.castSpeed());
    }

    private static double current(SpeedView speed) {
        if (speed.inWater()) {
            return speed.running() ? speed.swimRun() : speed.swimWalk();
        }
        return speed.running() ? speed.run() : speed.walk();
    }
}
