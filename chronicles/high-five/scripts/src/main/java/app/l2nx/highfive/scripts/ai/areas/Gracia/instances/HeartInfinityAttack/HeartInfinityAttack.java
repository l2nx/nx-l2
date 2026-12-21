/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.HeartInfinityAttack;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GraciaSeedsConfig;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.SeedOfInfinityManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.mechanics.stats.functions.FuncMul;
import app.l2nx.highfive.mechanics.stats.functions.StatFunction;
import app.l2nx.highfive.network.NpcStringId;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.enums.Movie;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowScreenMessage;
import app.l2nx.highfive.network.protocol.p267.serverpackets.NpcSay;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.ArrayUtil;
import app.l2nx.highfive.util.LocationUtil;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class HeartInfinityAttack extends Script {
    @SingleWriter
    private class HIAWorld extends InstanceWorld {
        private List<Npc> npcList = new ArrayList<>();
        private List<Npc> startroom = new ArrayList<>();
        private List<Npc> deadTumors = new ArrayList<>();
        private Npc ekimus;
        private Npc deadTumor;
        private List<Npc> hounds = new ArrayList<>(2);
        private int tumorCount = 0;
        private boolean bossAttacked = false;
        private long startTime = 0;
        private ScheduledFuture<?> timerTask;
        private ScheduledFuture<?> idleTask;
        private long tumorRespawnTime = 180 * 1000;
        private boolean conquestBegun = false;
        private boolean conquestEnded = false;
        private boolean houndBlocked = false;

        public HIAWorld() {}

        public void addTumorCount(int value) {
            WorldPartition.assertOwner();
            tumorCount += value;
        }

        public void addNpcList(Npc element) {
            WorldPartition.assertOwner();
            npcList.add(element);
        }

        public List<Npc> getStartroom() {
            WorldPartition.assertOwner();
            return Collections.unmodifiableList(new ArrayList<>(startroom));
        }

        public void addStartroom(Npc element) {
            WorldPartition.assertOwner();
            startroom.add(element);
        }

        public boolean isStartroomEmpty() {
            WorldPartition.assertOwner();
            return startroom.isEmpty();
        }

        public void clearStartroom() {
            WorldPartition.assertOwner();
            startroom.clear();
        }

        public void addDeadTumors(Npc element) {
            WorldPartition.assertOwner();
            deadTumors.add(element);
        }

        public void removeDeadTumors(Npc element) {
            WorldPartition.assertOwner();
            deadTumors.remove(element);
        }

        public Npc getDeadTumorsAt(int index) {
            WorldPartition.assertOwner();
            return deadTumors.get(index);
        }

        public int getDeadTumorsCount() {
            WorldPartition.assertOwner();
            return deadTumors.size();
        }

        public Npc getEkimus() {
            WorldPartition.assertOwner();
            return ekimus;
        }

        public void setEkimus(Npc ekimus) {
            WorldPartition.assertOwner();
            this.ekimus = ekimus;
        }

        public Npc getDeadTumor() {
            WorldPartition.assertOwner();
            return deadTumor;
        }

        public void setDeadTumor(Npc deadTumor) {
            WorldPartition.assertOwner();
            this.deadTumor = deadTumor;
        }

        public List<Npc> getHounds() {
            WorldPartition.assertOwner();
            return Collections.unmodifiableList(new ArrayList<>(hounds));
        }

        public void addHounds(Npc element) {
            WorldPartition.assertOwner();
            hounds.add(element);
        }

        public int getTumorCount() {
            WorldPartition.assertOwner();
            return tumorCount;
        }

        public boolean isBossAttacked() {
            WorldPartition.assertOwner();
            return bossAttacked;
        }

        public void setBossAttacked(boolean bossAttacked) {
            WorldPartition.assertOwner();
            this.bossAttacked = bossAttacked;
        }

        public long getStartTime() {
            WorldPartition.assertOwner();
            return startTime;
        }

        public void setStartTime(long startTime) {
            WorldPartition.assertOwner();
            this.startTime = startTime;
        }

        public ScheduledFuture<?> getTimerTask() {
            WorldPartition.assertOwner();
            return timerTask;
        }

        public void setTimerTask(ScheduledFuture<?> timerTask) {
            WorldPartition.assertOwner();
            this.timerTask = timerTask;
        }

        public ScheduledFuture<?> getIdleTask() {
            WorldPartition.assertOwner();
            return idleTask;
        }

        public void setIdleTask(ScheduledFuture<?> idleTask) {
            WorldPartition.assertOwner();
            this.idleTask = idleTask;
        }

        public long getTumorRespawnTime() {
            WorldPartition.assertOwner();
            return tumorRespawnTime;
        }

        public void addTumorRespawnTime(long value) {
            WorldPartition.assertOwner();
            tumorRespawnTime += value;
        }

        public boolean isConquestBegun() {
            WorldPartition.assertOwner();
            return conquestBegun;
        }

        public void setConquestBegun(boolean conquestBegun) {
            WorldPartition.assertOwner();
            this.conquestBegun = conquestBegun;
        }

        public boolean isConquestEnded() {
            WorldPartition.assertOwner();
            return conquestEnded;
        }

        public void setConquestEnded(boolean conquestEnded) {
            WorldPartition.assertOwner();
            this.conquestEnded = conquestEnded;
        }

        public boolean isHoundBlocked() {
            WorldPartition.assertOwner();
            return houndBlocked;
        }

        public void setHoundBlocked(boolean houndBlocked) {
            WorldPartition.assertOwner();
            this.houndBlocked = houndBlocked;
        }
    }

    private static final String qn = "HeartInfinityAttack";

    private static final int INSTANCEID = 121;
    private static final int INSTANCEPENALTY = 24;

    private static final int ABYSSGAZE = 32539;
    private static final int ALIVETUMOR = 18708;
    private static final int DEADTUMOR = 32535;
    private static final int EKIMUS = 29150;
    private static final int HOUND = 29151;
    private static final int COFFIN = 18710;

    // Seconds; taken from the L2-scripts emulator line.
    private static final int EKIMUS_IDLE_LIMIT = 180;

    // Ekimus' multipliers by living tumor count (the index); L2-scripts / L2Jts numbers, retail publishes none.
    private static final double[] P_DEF_BY_TUMORS = {0.06, 0.15, 0.3, 0.4, 0.6, 0.9, 1};
    private static final double[] M_DEF_BY_TUMORS = {0.12, 0.3, 0.7, 1.0, 1.5, 1.9, 2};
    private static final double[] HP_REGEN_BY_TUMORS = {0.25, 1.0, 2.0, 2.5, 3.0, 3.5, 4};

    private static final int[] ENTER_TELEPORT = {-179284, 205990, -15520};

    private static int[] NOTMOVE = {18668, 18711, ALIVETUMOR, DEADTUMOR};

    private static final int[] MONSTERS = {22516, 22520, 22522, 22524};

    // @formatter:off
    private static final int[][] ROOMS_MOBS = {
        {22520, -179949, 206751, -15521, 0, 60, 1},
        {22522, -179949, 206505, -15522, 0, 60, 1},
        {22532, -180207, 206362, -15512, 0, 60, 1},
        {22520, -180046, 206109, -15511, 0, 60, 1},
        {22526, -179843, 205686, -15511, 0, 60, 1},
        {22522, -179658, 206002, -15518, 0, 60, 1},
        {22526, -179465, 205648, -15498, 0, 60, 1},
        {22520, -179262, 205896, -15536, 0, 60, 1},
        {22526, -178907, 205950, -15509, 0, 60, 1},
        {22532, -179128, 206423, -15528, 0, 60, 1},
        {22522, -179262, 206890, -15524, 0, 60, 1},
        {22516, -177238, 208020, -15521, 0, 60, 1},
        {22522, -177202, 207533, -15516, 0, 60, 1},
        {22532, -176900, 207515, -15511, 0, 60, 1},
        {22524, -176847, 208022, -15523, 0, 60, 1},
        {22516, -176187, 207648, -15499, 0, 60, 1},
        {22522, -176044, 208039, -15524, 0, 60, 1},
        {22532, -176346, 208233, -15533, 0, 60, 1},
        {22524, -176440, 208594, -15527, 0, 60, 1},
        {22516, -176938, 208543, -15529, 0, 60, 1},
        {22524, -176763, 208108, -15523, 0, 60, 1},
        {22522, -176483, 207762, -15520, 0, 60, 1},
        {22526, -177125, 210766, -15517, 0, 60, 1},
        {22520, -176810, 210587, -15515, 0, 60, 1},
        {22522, -176820, 210975, -15528, 0, 60, 1},
        {22524, -176412, 210873, -15510, 0, 60, 1},
        {22526, -176261, 211197, -15511, 0, 60, 1},
        {22520, -176241, 211649, -15503, 0, 60, 1},
        {22522, -176656, 211884, -15516, 0, 60, 1},
        {22524, -176798, 211540, -15541, 0, 60, 1},
        {22526, -177130, 211694, -15533, 0, 60, 1},
        {22520, -177436, 211384, -15519, 0, 60, 1},
        {22522, -177138, 211159, -15524, 0, 60, 1},
        {22526, -179311, 212338, -15521, 0, 60, 1},
        {22522, -178985, 212502, -15513, 0, 60, 1},
        {22516, -179313, 212730, -15522, 0, 60, 1},
        {22520, -178966, 213036, -15510, 0, 60, 1},
        {22526, -179352, 213172, -15511, 0, 60, 1},
        {22522, -179696, 213427, -15514, 0, 60, 1},
        {22516, -180096, 213140, -15519, 0, 60, 1},
        {22520, -179957, 212724, -15530, 0, 60, 1},
        {22522, -180240, 212578, -15518, 0, 60, 1},
        {22520, -179891, 212271, -15520, 0, 60, 1},
        {22516, -179593, 212488, -15523, 0, 60, 1},
        {22516, -181746, 211163, -15515, 0, 60, 1},
        {22522, -182002, 211394, -15522, 0, 60, 1},
        {22526, -181796, 211647, -15511, 0, 60, 1},
        {22516, -182160, 211615, -15518, 0, 60, 1},
        {22520, -182322, 211843, -15510, 0, 60, 1},
        {22522, -182720, 211686, -15519, 0, 60, 1},
        {22520, -182721, 211231, -15535, 0, 60, 1},
        {22516, -182957, 210874, -15515, 0, 60, 1},
        {22526, -182705, 210606, -15526, 0, 60, 1},
        {22520, -182359, 210871, -15526, 0, 60, 1},
        {22522, -182051, 210644, -15521, 0, 60, 1},
        {22524, -181994, 208452, -15514, 0, 60, 1},
        {22516, -182342, 208661, -15510, 0, 60, 1},
        {22526, -182471, 208349, -15519, 0, 60, 1},
        {22520, -182960, 208335, -15504, 0, 60, 1},
        {22524, -182751, 207925, -15514, 0, 60, 1},
        {22516, -182671, 207442, -15531, 0, 60, 1},
        {22520, -182276, 207438, -15527, 0, 60, 1},
        {22526, -181975, 207353, -15520, 0, 60, 1},
        {22524, -181989, 207795, -15527, 0, 60, 1},
        {22516, -181744, 207997, -15520, 0, 60, 1},
        {22520, -182318, 208070, -15523, 0, 60, 1},
        {18667, -178430, 211520, -15504, 28672, 120, 1},
        {18668, -177341, 209129, -15504, 16384, 120, 1},
        {18711, -178067, 207862, -15504, 8192, 120, 1},
        {18667, -180679, 207614, -15520, 61439, 120, 1},
        {18668, -181761, 209949, -15520, 49151, 120, 1},
        {18711, -180328, 211686, -15504, 36863, 120, 1}
    };

    private static final int[][] ROOMS_TUMORS = {
        {18708, -179779, 212540, -15520, 49151, 0, 1},
        {18708, -177028, 211135, -15520, 36863, 0, 1},
        {18708, -176355, 208043, -15520, 28672, 0, 1},
        {18708, -179284, 205990, -15520, 16384, 0, 1},
        {18708, -182268, 208218, -15520, 4096, 0, 1},
        {18708, -182069, 211140, -15520, 61439, 0, 1}
    };

    protected static final int[][] ROOMS_BOSSES = {
        {25637, -179303, 213090, -15504, 49151, 0, 1},
        {25638, -176426, 211219, -15504, 36863, 0, 1},
        {25639, -177040, 207870, -15504, 28672, 0, 1},
        {25640, -179762, 206479, -15504, 16384, 0, 1},
        {25641, -182388, 207599, -15504, 4096, 0, 1},
        {25642, -182733, 211096, -15504, 61439, 0, 1}
    };
    // @formatter:on

    private static ZoneType zone() {
        return ZoneManager.getInstance().getZoneByName("Heart of Infinity Attack");
    }

    public HeartInfinityAttack() {
        addStartNpc(ABYSSGAZE);
        addTalkId(ABYSSGAZE);
        addStartNpc(DEADTUMOR);
        addTalkId(DEADTUMOR);
        addStartNpc(32536);
        addTalkId(32536);

        for (int id : NOTMOVE) {
            addSpawnId(id);
        }

        addAggroRangeEnterId(18668);

        addAttackId(EKIMUS);

        addKillId(ALIVETUMOR);
        addKillId(EKIMUS);
        addKillId(18711);
    }

    private void teleportPlayer(Player player, int[] coords, int instanceId) {
        player.setInstanceId(instanceId);
        player.teleToLocation(coords[0], coords[1], coords[2]);
    }

    private boolean checkConditions(Player player) {
        final Party party = player.getParty();
        if (party == null) {
            player.sendPacket(SystemMessageId.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);
            return false;
        }

        if (party.getLeader() != player) {
            player.sendPacket(SystemMessageId.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            return false;
        }

        if ((party.getCommandChannel() == null) || (party.getCommandChannel().getLeader() != player)) {
            player.sendPacket(SystemMessageId.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            return false;
        }

        if ((party.getCommandChannel().getMemberCount() < GraciaSeedsConfig.HEART_ATTACK_MIN_PLAYERS)
                || (party.getCommandChannel().getMemberCount() > GraciaSeedsConfig.HEART_ATTACK_MAX_PLAYERS)) {
            party.getCommandChannel()
                    .broadcastPacket(new SystemMessage(
                            SystemMessageId.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY));
            return false;
        }

        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            party.getCommandChannel().collectMembers(members);
            for (Player partyMember : members) {
                if ((partyMember.getLevel() < 75) || (partyMember.getLevel() > 85)) {
                    final SystemMessage sm = new SystemMessage(2097);
                    sm.addPcName(partyMember);
                    party.getCommandChannel().broadcastPacket(sm);
                    return false;
                }

                if (!LocationUtil.checkIfInRange(1000, player, partyMember, true)) {
                    final SystemMessage sm = new SystemMessage(2096);
                    sm.addPcName(partyMember);
                    party.getCommandChannel().broadcastPacket(sm);
                    return false;
                }

                final Long reentertime = InstanceManager.getInstance().getInstanceTime(partyMember, INSTANCEID);
                if (ClockBridge.wallMillis() < reentertime) {
                    final SystemMessage sm = new SystemMessage(2100);
                    sm.addPcName(partyMember);
                    party.getCommandChannel().broadcastPacket(sm);
                    return false;
                }
            }
        }

        return true;
    }

    protected void enterInstance(Player player, int[] coords) {
        InstanceWorld world = InstanceManager.getInstance().getPlayerWorld(player);

        if (world != null) {
            if (!(world instanceof HIAWorld)) {
                player.sendPacket(
                        SystemMessageId
                                .YOU_HAVE_ENTERED_ANOTHER_INSTANCE_ZONE_THEREFORE_YOU_CANNOT_ENTER_CORRESPONDING_DUNGEON);
                return;
            }

            teleportPlayer(player, coords, world.getInstanceId());
            return;
        }

        if (checkConditions(player)) {
            world = new HIAWorld();
            world.setInstance(InstanceManager.getInstance().createDynamicInstance(INSTANCEID));
            InstanceManager.getInstance().addWorld(world);
            log.info(
                    "Heart Infinity Attack started {} Instance: {} created by player: {}",
                    INSTANCEID,
                    world.getInstanceId(),
                    player.getName());

            final Party party = player.getParty();
            if ((party == null) || (party.getCommandChannel() == null)) {
                teleportPlayer(player, coords, world.getInstanceId());
                world.addAllowed(player);
            } else {
                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    party.getCommandChannel().collectMembers(members);
                    for (Player partyMember : members) {
                        teleportPlayer(partyMember, coords, world.getInstanceId());
                        world.addAllowed(partyMember);
                        if (partyMember.getQuestState(qn) == null) {
                            newQuestState(partyMember);
                        }
                    }
                }
            }

            broadCastPacket(
                    ((HIAWorld) world),
                    new ExShowScreenMessage(
                            NpcStringId.YOU_WILL_PARTICIPATE_IN_S1_S2_SHORTLY_BE_PREPARED_FOR_ANYTHING, 2, 8000));
            final Npc npc = addSpawn(32536, -179376, 206111, -15538, 16384, false, 0, false, world.getInstanceId());
            ((HIAWorld) world).addStartroom(npc);
        }
    }

    protected void notifyEchmusEntrance(HIAWorld world) {
        if (world.isConquestBegun()) {
            return;
        }

        world.setConquestBegun(true);
        WorldPartition.loop()
                .schedule(
                        () -> {
                            playMovie(world, Movie.SC_ECHMUS_OPENING);
                            WorldPartition.loop().schedule(() -> conquestBegins(world), 62500, TimeUnit.MILLISECONDS);
                        },
                        20000,
                        TimeUnit.MILLISECONDS);
    }

    protected void conquestBegins(HIAWorld world) {
        if (!world.isStartroomEmpty()) {
            for (Npc npc : world.getStartroom()) {
                if (npc != null) {
                    npc.deleteMe();
                }
            }

            world.clearStartroom();
        }

        for (int[] spawn : ROOMS_TUMORS) {
            for (int i = 0; i < spawn[6]; i++) {
                final Npc npc = addSpawn(
                        spawn[0], spawn[1], spawn[2], spawn[3], spawn[4], false, 0, false, world.getInstanceId());
                npc.setCurrentHp(npc.getMaxHp() * .5);
                world.addNpcList(npc);
            }
        }

        for (int[] spawn : ROOMS_MOBS) {
            for (int i = 0; i < spawn[6]; i++) {
                final Npc npc = addSpawn(
                        spawn[0], spawn[1], spawn[2], spawn[3], spawn[4], false, 0, false, world.getInstanceId());
                npc.getSpawn().setRespawnDelay(spawn[5]);
                npc.getSpawn().setAmount(1);
                if (spawn[5] > 0) {
                    npc.getSpawn().startRespawn();
                } else {
                    npc.getSpawn().stopRespawn();
                }
            }
        }

        InstanceManager.getInstance()
                .getInstance(world.getInstanceId())
                .getDoor(14240102)
                .openMe();
        broadCastPacket(
                world,
                new ExShowScreenMessage(
                        NpcStringId.YOU_CAN_HEAR_THE_UNDEAD_OF_EKIMUS_RUSHING_TOWARD_YOU_S1_S2_IT_HAS_NOW_BEGUN,
                        2,
                        8000));
        world.setEkimus(addSpawn(EKIMUS, -179537, 208854, -15504, 16384, false, 0, false, world.getInstanceId()));
        world.getEkimus()
                .broadcastPacket(new NpcSay(
                        world.getEkimus().getObjectId(),
                        ChatType.SHOUT,
                        world.getEkimus().getId(),
                        NpcStringId.I_SHALL_ACCEPT_YOUR_CHALLENGE_S1_COME_AND_DIE_IN_THE_ARMS_OF_IMMORTALITY));
        world.addHounds(addSpawn(HOUND, -179224, 209624, -15504, 16384, false, 0, false, world.getInstanceId()));
        world.addHounds(addSpawn(HOUND, -179880, 209464, -15504, 16384, false, 0, false, world.getInstanceId()));
        world.setStartTime(ClockBridge.gameMillis());
        world.setTimerTask(WorldPartition.loop()
                .scheduleAtFixedRate(new TimerTask(world), 298 * 1000, 5 * 60 * 1000, TimeUnit.MILLISECONDS));
        // Delayed so it does not replace the start message on screen; a hit meanwhile cancels the announcement.
        world.setIdleTask(WorldPartition.loop().schedule(() -> announceIdleLimit(world), 8, TimeUnit.SECONDS));
    }

    private void announceIdleLimit(HIAWorld world) {
        restartIdleLimit(world);
        broadCastPacket(
                world,
                new ExShowScreenMessage(
                        NpcStringId
                                .THERE_IS_NO_PARTY_CURRENTLY_CHALLENGING_EKIMUS_N_IF_NO_PARTY_ENTERS_WITHIN_S1_SECONDS_THE_ATTACK_ON_THE_HEART_OF_IMMORTALITY_WILL_FAIL,
                        2,
                        8000,
                        String.valueOf(EKIMUS_IDLE_LIMIT)));
    }

    private void restartIdleLimit(HIAWorld world) {
        world.getIdleTask().cancel(false);
        world.setIdleTask(WorldPartition.loop()
                .schedule(
                        () -> endConquest(world, NpcStringId.YOU_HAVE_FAILED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE),
                        EKIMUS_IDLE_LIMIT,
                        TimeUnit.SECONDS));
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        final InstanceWorld tmpworld = InstanceManager.getInstance().getPlayerWorld(player);
        if (tmpworld instanceof HIAWorld) {
            final HIAWorld world = (HIAWorld) tmpworld;

            if (event.startsWith("warpechmus")) {
                broadCastPacket(
                        world,
                        new ExShowScreenMessage(
                                NpcStringId.S1_S_PARTY_HAS_MOVED_TO_A_DIFFERENT_LOCATION_THROUGH_THE_CRACK_IN_THE_TUMOR,
                                2,
                                8000));
                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    player.getParty().collectMembers(members);
                    for (Player partyMember : members) {
                        if (partyMember.isInsideRadius3D(player, 800)) {
                            partyMember.teleToLocation(-179548, 209584, -15504, true);
                        }
                    }
                }

                notifyEchmusEntrance(world);
            } else if (event.startsWith("reenterechmus")) {
                if (!player.destroyItemByItemId(ItemProcessType.FEE, 13797, 3, player, true)) {
                    return null;
                }

                notifyEkimusRoomEntrance(world);
                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    player.getParty().collectMembers(members);
                    for (Player partyMember : members) {
                        if (partyMember.isInsideRadius3D(player, 400)) {
                            partyMember.teleToLocation(-179548, 209584, -15504, true);
                        }
                    }
                }
            } else if (event.startsWith("warp")) {
                // The dialog of a dead tumor stays open after it revived, with no other tumor dead.
                if ((world.getDeadTumorsCount() == 0)
                        || !player.destroyItemByItemId(ItemProcessType.FEE, 13797, 1, player, true)) {
                    return null;
                }

                final Location loc = world.getDeadTumorsAt(getRandom(world.getDeadTumorsCount()))
                        .getLocation();
                if (loc != null) {
                    broadCastPacket(
                            world,
                            new ExShowScreenMessage(
                                    NpcStringId
                                            .S1_S_PARTY_HAS_MOVED_TO_A_DIFFERENT_LOCATION_THROUGH_THE_CRACK_IN_THE_TUMOR,
                                    2,
                                    8000));
                    try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                        player.getParty().collectMembers(members);
                        for (Player partyMember : members) {
                            if (partyMember.isInsideRadius3D(player, 500)) {
                                partyMember.teleToLocation(loc, true);
                            }
                        }
                    }
                }
            }
        }

        return null;
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        final int npcId = npc.getId();
        QuestState qs = player.getQuestState(qn);
        if (qs == null) {
            qs = newQuestState(player);
        }

        if (npcId == ABYSSGAZE) {
            enterInstance(player, ENTER_TELEPORT);
        }

        return "";
    }

    @Override
    public void onAggroRangeEnter(Npc npc, Player player, boolean isSummon) {
        final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(npc);
        if (tmpworld instanceof HIAWorld) {
            final HIAWorld world = (HIAWorld) tmpworld;

            if (npc.getId() == 18668) {
                for (int i = 0; i < getRandom(1, 4); i++) {
                    addSpawn(getRandomEntry(MONSTERS), npc.getLocation(), world.getInstanceId());
                }

                npc.doDie(npc);
            }
        }
    }

    @Override
    public void onAttack(Npc npc, Player attacker, int damage, boolean isSummon, Skill skill) {
        final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(npc);
        if (tmpworld instanceof HIAWorld) {
            final HIAWorld world = (HIAWorld) tmpworld;
            if (!world.isBossAttacked()) {
                world.setBossAttacked(true);
                final Calendar reenter = ClockBridge.calendar();
                reenter.add(Calendar.HOUR, INSTANCEPENALTY);

                final SystemMessage sm = new SystemMessage(
                        SystemMessageId
                                .INSTANT_ZONE_S1_S_ENTRY_HAS_BEEN_RESTRICTED_YOU_CAN_CHECK_THE_NEXT_POSSIBLE_ENTRY_TIME_BY_USING_THE_COMMAND_INSTANCEZONE);
                sm.addInstanceName(INSTANCEID);

                for (Player player : tmpworld.getAllowed()) {
                    if (player != null) {
                        InstanceManager.getInstance().setInstanceTime(player, INSTANCEID, reenter.getTimeInMillis());
                        if (player.isOnline()) {
                            player.sendPacket(sm);
                        }
                    }
                }
            }

            // A hit reaches the script one pass later, when the conquest may be over.
            if ((npc.getId() == EKIMUS) && !world.isConquestEnded()) {
                restartIdleLimit(world);
                for (Npc mob : world.getHounds()) {
                    mob.asMonster().addDamageHate(attacker, 0, 500);
                    mob.setRunning();
                    mob.getAI().setIntentionAttack(attacker);
                }
            }
        }
    }

    @Override
    public void onSpawn(Npc npc) {
        if (ArrayUtil.contains(NOTMOVE, npc.getId())) {
            npc.setRandomWalking(false);
            npc.setImmobilized(true);
        }

        if (npc.getId() == HOUND) {
            npc.setRandomWalking(false);
            npc.setImmobilized(true);
        }

        final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(npc);
        if (tmpworld instanceof HIAWorld) {
            final HIAWorld world = (HIAWorld) tmpworld;
            if (npc.getId() == ALIVETUMOR) {
                world.addTumorCount(1);
                handleEkimusStats(world);
            }

            if (npc.getId() == DEADTUMOR) {
                final int tag = world.getParameters().getInt("tag", -1);
                world.setParameter("tag", tag + 1);
            }
        }
    }

    @Override
    public void onKill(Npc npc, Player player, boolean isSummon) {
        final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(npc);
        if (tmpworld instanceof HIAWorld) {
            final HIAWorld world = (HIAWorld) tmpworld;
            final Location loc = npc.getLocation();
            if (npc.getId() == ALIVETUMOR) {
                world.addTumorCount(-1);
                npc.dropItem(player, 13797, getRandom(2, 5));
                npc.deleteMe();
                world.setDeadTumor(addSpawn(DEADTUMOR, loc, world.getInstanceId()));
                world.addDeadTumors(world.getDeadTumor());
                WorldPartition.loop()
                        .schedule(
                                new TumorRevival(world.getDeadTumor(), world),
                                world.getTumorRespawnTime(),
                                TimeUnit.MILLISECONDS);
                WorldPartition.loop()
                        .schedule(
                                new RegenerationCoffinSpawn(world.getDeadTumor(), world), 20000, TimeUnit.MILLISECONDS);
                if (world.getTumorCount() < 1) {
                    world.setHoundBlocked(true);
                    // Out of Ekimus' control the hounds stand helpless but stay mortal.
                    for (Npc hound : world.getHounds()) {
                        hound.setParalyzed(true);
                        hound.startParalyze();
                    }

                    broadCastPacket(
                            world,
                            new ExShowScreenMessage(
                                    NpcStringId
                                            .WITH_ALL_CONNECTIONS_TO_THE_TUMOR_SEVERED_EKIMUS_HAS_LOST_ITS_POWER_TO_CONTROL_THE_FERAL_HOUND,
                                    2,
                                    8000));
                } else {
                    broadCastPacket(
                            world,
                            new ExShowScreenMessage(
                                    NpcStringId.THE_TUMOR_INSIDE_S1_THAT_HAS_PROVIDED_ENERGY_N_TO_EKIMUS_IS_DESTROYED,
                                    2,
                                    8000));
                }

                handleEkimusStats(world);
            }

            if (npc.getId() == EKIMUS) {
                endConquest(
                        world,
                        NpcStringId.CONGRATULATIONS_YOU_HAVE_SUCCEEDED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE);
                SeedOfInfinityManager.notifyEkimusKill();
                playMovie(world, Movie.SC_ECHMUS_SUCCESS);
            }

            if (npc.getId() == 18711) {
                world.addTumorRespawnTime(8 * 1000);
            }
        }
    }

    private class TumorRevival implements Runnable {
        private final Npc deadTumor;
        private final HIAWorld world;

        public TumorRevival(Npc deadTumor, HIAWorld world) {
            this.deadTumor = world.getDeadTumor();
            this.world = world;
        }

        @Override
        public void run() {
            if (world.isConquestEnded()) {
                return;
            }

            final Npc alivetumor = addSpawn(ALIVETUMOR, deadTumor.getLocation(), world.getInstanceId());
            alivetumor.setCurrentHp(alivetumor.getMaxHp() * .25);
            notifyTumorRevival(world);
            world.addNpcList(alivetumor);
            world.removeDeadTumors(deadTumor);
            deadTumor.deleteMe();
            final int tag = world.getParameters().getInt("tag", -1);
            world.setParameter("tag", tag - 1);
        }
    }

    private class TimerTask implements Runnable {
        private final HIAWorld world;

        TimerTask(HIAWorld world) {
            this.world = world;
        }

        @Override
        public void run() {
            final long time = ((world.getStartTime() + (25 * 60 * 1000)) - ClockBridge.gameMillis()) / 60000;
            if (time == 0) {
                endConquest(world, NpcStringId.YOU_HAVE_FAILED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE);
            } else {
                for (int[] spawn : ROOMS_BOSSES) {
                    for (int i = 0; i < spawn[6]; i++) {
                        addSpawn(
                                spawn[0],
                                spawn[1],
                                spawn[2],
                                spawn[3],
                                spawn[4],
                                false,
                                0,
                                false,
                                world.getInstanceId());
                    }
                }
            }
        }
    }

    protected void notifyTumorRevival(HIAWorld world) {
        if (world.isHoundBlocked()) {
            world.setHoundBlocked(false);
            for (Npc hound : world.getHounds()) {
                hound.setParalyzed(false);
            }

            broadCastPacket(
                    world,
                    new ExShowScreenMessage(
                            NpcStringId
                                    .WITH_THE_CONNECTION_TO_THE_TUMOR_RESTORED_EKIMUS_HAS_REGAINED_CONTROL_OVER_THE_FERAL_HOUND,
                            2,
                            8000));
        } else {
            broadCastPacket(
                    world,
                    new ExShowScreenMessage(
                            NpcStringId
                                    .THE_TUMOR_INSIDE_S1_HAS_BEEN_COMPLETELY_RESURRECTED_N_AND_STARTED_TO_ENERGIZE_EKIMUS_AGAIN,
                            2,
                            8000));
        }
    }

    private class RegenerationCoffinSpawn implements Runnable {
        private final Npc deadTumor;
        private final HIAWorld world;

        public RegenerationCoffinSpawn(Npc deadTumor, HIAWorld world) {
            this.deadTumor = world.getDeadTumor();
            this.world = world;
        }

        @Override
        public void run() {
            if (world.isConquestEnded()) {
                return;
            }

            for (int i = 0; i < 4; i++) {
                final Npc worm = addSpawn(COFFIN, deadTumor.getLocation(), world.getInstanceId());
                world.addNpcList(worm);
            }
        }
    }

    private void handleEkimusStats(HIAWorld world) {
        final Npc ekimus = world.getEkimus();
        final int tumors = world.getTumorCount();
        final int order = StatFunction.MUL.getOrder();
        ekimus.removeStatsOwner(world);
        ekimus.addStatFuncs(List.of(
                new FuncMul(Stat.POWER_DEFENCE, order, world, P_DEF_BY_TUMORS[tumors], null),
                new FuncMul(Stat.MAGIC_DEFENCE, order, world, M_DEF_BY_TUMORS[tumors], null),
                new FuncMul(Stat.REGENERATE_HP_RATE, order, world, HP_REGEN_BY_TUMORS[tumors], null)));
    }

    public void notifyEkimusRoomEntrance(HIAWorld world) {
        for (Player player : zone().getPlayersInside()) {
            if (player != null) {
                player.teleToLocation(-179537, 211233, -15472, true);
            }
        }

        WorldPartition.loop()
                .schedule(
                        () -> broadCastPacket(
                                world,
                                new ExShowScreenMessage(
                                        NpcStringId
                                                .EKIMUS_HAS_SENSED_ABNORMAL_ACTIVITY_NTHE_ADVANCING_PARTY_IS_FORCEFULLY_EXPELLED,
                                        2,
                                        8000)),
                        10000,
                        TimeUnit.MILLISECONDS);
    }

    private void endConquest(HIAWorld world, NpcStringId result) {
        world.getTimerTask().cancel(false);
        world.getIdleTask().cancel(false);
        broadCastPacket(world, new ExShowScreenMessage(result, 2, 8000));
        world.setConquestEnded(true);
        final Instance inst = InstanceManager.getInstance().getInstance(world.getInstanceId());
        if (inst != null) {
            inst.removeNpcs();
            if (inst.getPlayerCount() == 0) {
                inst.setDuration(5 * 60000);
            } else {
                inst.setDuration(5 * 60000);
                inst.setEmptyDestroyTime(5 * 60000);
            }
        }
    }

    protected void broadCastPacket(HIAWorld world, ServerPacket packet) {
        for (Player player : world.getAllowed()) {
            if ((player != null) && player.isOnline() && (player.getInstanceId() == world.getInstanceId())) {
                player.sendPacket(packet);
            }
        }
    }
}
