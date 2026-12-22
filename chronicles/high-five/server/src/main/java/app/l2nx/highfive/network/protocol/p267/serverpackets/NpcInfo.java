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
import app.l2nx.highfive.replication.view.NpcShown;
import app.l2nx.highfive.world.view.ClanCrests;
import app.l2nx.highfive.world.view.NpcLooksView;
import app.l2nx.highfive.world.view.SpeedView;
import app.l2nx.network.codec.PacketWriter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class NpcInfo extends ServerPacket {
    static final int NPC_ID_OFFSET = 1_000_000;
    private static final int NO_CLIENT_STRING = -1;
    private static final int WITH_SUMMON_ANIMATION = 2;
    private static final int SWIMMING = 1;
    private static final int FLYING = 2;

    /** 210 bytes, a name and a title. */
    private static final int SIZE_HINT = 256;

    private final NpcShown npc;

    @Override
    protected int sizeHint() {
        return SIZE_HINT;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        final NpcLooksView looks = npc.looks();
        final SpeedView speed = npc.speed();
        ServerPackets.NPC_INFO.writeId(this, buffer);
        buffer.writeInt(npc.handle());
        buffer.writeInt(looks.displayId() + NPC_ID_OFFSET);
        buffer.writeInt(npc.attackable());
        buffer.writeInt(npc.place().x());
        buffer.writeInt(npc.place().y());
        buffer.writeInt(npc.place().z());
        buffer.writeInt(npc.place().heading());
        buffer.writeInt(0);
        writeSpeed(speed, buffer);
        buffer.writeDouble(looks.collisionRadius());
        buffer.writeDouble(looks.collisionHeight());
        buffer.writeInt(zeroIfNull(looks.rightHand()));
        buffer.writeInt(0); // chest
        buffer.writeInt(zeroIfNull(looks.leftHand()));
        buffer.writeByte(1); // name above the head
        buffer.writeByte(speed.running());
        buffer.writeByte(npc.activity().inCombat());
        buffer.writeByte(npc.vitals().looksDead());
        buffer.writeByte(looks.summoned() ? WITH_SUMMON_ANIMATION : 0);
        buffer.writeInt(NO_CLIENT_STRING);
        buffer.writeString(looks.name());
        buffer.writeInt(NO_CLIENT_STRING);
        buffer.writeString(looks.title());
        buffer.writeInt(0); // title color, 0 is the client's own
        buffer.writeInt(looks.pvpFlag());
        buffer.writeInt(looks.karma());
        buffer.writeInt(looks.visualEffects());
        writeCrests(looks.crests(), buffer);
        buffer.writeByte(speed.inWater() ? SWIMMING : speed.flying() ? FLYING : 0);
        buffer.writeByte(looks.team().getId());
        buffer.writeDouble(looks.collisionRadius());
        buffer.writeDouble(looks.collisionHeight());
        buffer.writeInt(looks.enchantEffect());
        buffer.writeInt(speed.flying());
        buffer.writeInt(0);
        buffer.writeInt(looks.colorEffect());
        buffer.writeByte(looks.targetable());
        buffer.writeByte(looks.nameShown());
        buffer.writeInt(looks.specialVisualEffects());
        buffer.writeInt(looks.displayEffect());
    }

    private static void writeSpeed(SpeedView speed, PacketWriter buffer) {
        final int run = (int) Math.round(speed.run());
        final int walk = (int) Math.round(speed.walk());
        final int flyRun = speed.flying() ? run : 0;
        final int flyWalk = speed.flying() ? walk : 0;
        buffer.writeInt(speed.castSpeed());
        buffer.writeInt(speed.attackSpeed());
        buffer.writeInt(run);
        buffer.writeInt(walk);
        buffer.writeInt((int) Math.round(speed.swimRun()));
        buffer.writeInt((int) Math.round(speed.swimWalk()));
        buffer.writeInt(flyRun);
        buffer.writeInt(flyWalk);
        buffer.writeInt(flyRun);
        buffer.writeInt(flyWalk);
        buffer.writeDouble(speed.movementMultiplier());
        buffer.writeDouble(speed.attackMultiplier());
    }

    private static void writeCrests(ClanCrests crests, PacketWriter buffer) {
        buffer.writeInt(crests == null ? 0 : crests.clanId());
        buffer.writeInt(crests == null ? 0 : zeroIfNull(crests.crestId()));
        buffer.writeInt(crests == null ? 0 : zeroIfNull(crests.allianceId()));
        buffer.writeInt(crests == null ? 0 : zeroIfNull(crests.allianceCrestId()));
    }
}
