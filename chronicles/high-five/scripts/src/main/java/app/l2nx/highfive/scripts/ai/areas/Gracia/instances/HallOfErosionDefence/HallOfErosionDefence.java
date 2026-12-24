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
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.HallOfErosionDefence;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GraciaSeedsConfig;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.QuestGuard;
import app.l2nx.highfive.entity.groups.AbstractPlayerGroup;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.SeedOfInfinityManager;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.reflection.EntryRefusals;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.scripts.ai.areas.Gracia.instances.Marches;
import app.l2nx.highfive.scripts.quests.Q00697_DefendTheHallOfErosion.Q00697_DefendTheHallOfErosion;
import app.l2nx.highfive.util.LocationUtil;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ArrayUtils;

@Slf4j
public class HallOfErosionDefence extends Script {
    @SingleWriter
    protected class HEDWorld extends InstanceWorld {
        private final List<Attackable> undead = new ArrayList<>();
        private final List<Npc> seeds = new ArrayList<>();
        private final Marches marches = new Marches();
        private List<Npc> deadTumors = new ArrayList<>();
        private long startTime = 0;
        private ScheduledFuture<?> finishTask = null;
        private boolean ended;
        private boolean soulwagonSpawned;
        private int tumorKillCount;
        private long tumorRespawnTime = 180 * 1000;

        /** Its instance can be closed before the end: empty, or by a game master. */
        private boolean isOver() {
            WorldPartition.assertOwner();
            return ended || (InstanceManager.getInstance().getInstance(getInstanceId()) == null);
        }

        private void end() {
            WorldPartition.assertOwner();
            ended = true;
            marches.clear();
            undead.clear();
            seeds.clear();
        }

        public List<Npc> getDeadTumors() {
            WorldPartition.assertOwner();
            return Collections.unmodifiableList(new ArrayList<>(deadTumors));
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

        public boolean isDeadTumorsEmpty() {
            WorldPartition.assertOwner();
            return deadTumors.isEmpty();
        }

        public int getDeadTumorsCount() {
            WorldPartition.assertOwner();
            return deadTumors.size();
        }

        public void clearDeadTumors() {
            WorldPartition.assertOwner();
            deadTumors.clear();
        }

        public long getStartTime() {
            WorldPartition.assertOwner();
            return startTime;
        }

        public void setStartTime(long startTime) {
            WorldPartition.assertOwner();
            this.startTime = startTime;
        }

        public ScheduledFuture<?> getFinishTask() {
            WorldPartition.assertOwner();
            return finishTask;
        }

        public void setFinishTask(ScheduledFuture<?> finishTask) {
            WorldPartition.assertOwner();
            this.finishTask = finishTask;
        }
    }

    private static final int INSTANCEID = 120;
    private static final int MOUTHOFEKIMUS = 32537;
    private static final int TUMOR_ALIVE = 18708;
    private static final int TUMOR_DEAD = 32535;
    private static final int SEED = 32541;

    /** The next room begins 1,160 from a tumor, behind rock. */
    private static final int ROOM_OF_A_TUMOR = 1000;
    /** In {@code Routes.xml}, with the number of the seed in {@link #SEEDS_SPAWN}, from 1. */
    private static final String ROUTE_TO_SEED = "hall_of_erosion_defence_";

    private static final int[] ENTER_TELEPORT = {-179659, 211061, -12784};

    private static int[] NOTMOVE = {18667, 18668, 18708, 18709, 18711, TUMOR_DEAD, SEED};

    private static final int[] MONSTERS = {22516, 22520, 22522, 22524, 22526, 22532};

    // @formatter:off
    private static final int[][] SEEDS_SPAWN = {
        {SEED, -178418, 211653, -12029, 49151, 0, 1},
        {SEED, -178417, 206558, -12029, 16384, 0, 1},
        {SEED, -180911, 206551, -12029, 16384, 0, 1},
        {SEED, -180911, 211652, -12029, 49151, 0, 1}
    };

    private static final int[][] TUMOR_DEAD_SPAWN = {
        {TUMOR_DEAD, -176036, 210002, -11948, 36863, 0, 1},
        {TUMOR_DEAD, -176039, 208203, -11948, 28672, 0, 1},
        {TUMOR_DEAD, -183288, 208205, -11948, 4096, 0, 1},
        {TUMOR_DEAD, -183290, 210004, -11948, 61439, 0, 1}
    };

    protected static final int[][] TUMOR_ALIVE_SPAWN = {
        {TUMOR_ALIVE, -176036, 210002, -11948, 36863, 0, 1},
        {TUMOR_ALIVE, -176039, 208203, -11948, 28672, 0, 1},
        {TUMOR_ALIVE, -183288, 208205, -11948, 4096, 0, 1},
        {TUMOR_ALIVE, -183290, 210004, -11948, 61439, 0, 1}
    };

    private static final int[][] ROOMS_MOBS = {
        {22516, -180364, 211944, -12019, 0, 60, 1},
        {22516, -181616, 211413, -12015, 0, 60, 1},
        {22520, -181404, 211042, -12023, 0, 60, 1},
        {22522, -181558, 212227, -12035, 0, 60, 1},
        {22522, -180459, 212322, -12018, 0, 60, 1},
        {22524, -180428, 211180, -12014, 0, 60, 1},
        {22524, -180718, 212162, -12028, 0, 60, 1},
        {22532, -183114, 209397, -11923, 0, 60, 1},
        {22532, -182917, 210495, -11925, 0, 60, 1},
        {22516, -183918, 210225, -11934, 0, 60, 1},
        {22532, -183862, 209909, -11932, 0, 60, 1},
        {22532, -183246, 210631, -11923, 0, 60, 1},
        {22522, -182971, 210522, -11924, 0, 60, 1},
        {22522, -183485, 209406, -11921, 0, 60, 1},
        {22516, -183032, 208822, -11923, 0, 60, 1},
        {22516, -182709, 207817, -11929, 0, 60, 1},
        {22520, -182964, 207746, -11924, 0, 60, 1},
        {22520, -183385, 208847, -11922, 0, 60, 1},
        {22526, -183684, 208847, -11926, 0, 60, 1},
        {22526, -183530, 208725, -11926, 0, 60, 1},
        {22532, -183968, 207603, -11928, 0, 60, 1},
        {22532, -183608, 208567, -11926, 0, 60, 1},
        {22526, -181471, 207159, -12020, 0, 60, 1},
        {22526, -180213, 207042, -12013, 0, 60, 1},
        {22532, -180213, 206506, -12010, 0, 60, 1},
        {22532, -181720, 206643, -12016, 0, 60, 1},
        {22516, -181743, 206643, -12018, 0, 60, 1},
        {22516, -181028, 205739, -12030, 0, 60, 1},
        {22520, -181431, 205980, -12040, 0, 60, 1},
        {22524, -178964, 207168, -12014, 0, 60, 1},
        {22524, -177658, 207037, -12019, 0, 60, 1},
        {22522, -177730, 206558, -12016, 0, 60, 1},
        {22522, -179132, 206650, -12011, 0, 60, 1},
        {22526, -179132, 206155, -12017, 0, 60, 1},
        {22526, -178277, 205754, -12031, 0, 60, 1},
        {22516, -178716, 205802, -12020, 0, 60, 1},
        {22532, -176565, 207839, -11929, 0, 60, 1},
        {22532, -176281, 208822, -11923, 0, 60, 1},
        {22520, -175791, 208804, -11923, 0, 60, 1},
        {22520, -176259, 207689, -11923, 0, 60, 1},
        {22526, -175849, 207508, -11929, 0, 60, 1},
        {22526, -175453, 208250, -11930, 0, 60, 1},
        {22524, -175738, 207914, -11946, 0, 60, 1},
        {22526, -176339, 209425, -11923, 0, 60, 1},
        {22526, -176586, 210424, -11928, 0, 60, 1},
        {22516, -176586, 210546, -11923, 0, 60, 1},
        {22516, -175847, 209365, -11922, 0, 60, 1},
        {22520, -175496, 209498, -11924, 0, 60, 1},
        {22520, -175538, 210252, -11940, 0, 60, 1},
        {22524, -175527, 209744, -11928, 0, 60, 1},
        {22520, -177940, 210876, -12005, 0, 60, 1},
        {22520, -178935, 210903, -12018, 0, 60, 1},
        {22522, -179331, 211365, -12013, 0, 60, 1},
        {22522, -177637, 211579, -12015, 0, 60, 1},
        {22526, -177837, 212356, -12037, 0, 60, 1},
        {22526, -179030, 212261, -12018, 0, 60, 1},
        {22532, -178367, 212328, -12031, 0, 60, 1},
        {18667, -179664, 209443, -12476, 16384, 120, 1},
        {18711, -179093, 209738, -12480, 40279, 120, 1},
        {18667, -178248, 209688, -12479, 24320, 120, 1},
        {18668, -177998, 209100, -12480, 16304, 120, 1},
        {18711, -178246, 208493, -12480, 8968, 120, 1},
        {18668, -178808, 208339, -12480, -1540, 120, 1},
        {18711, -179663, 208738, -12480, 0, 120, 1},
        {18711, -180498, 208330, -12467, 3208, 120, 1},
        {18667, -181070, 208502, -12467, -7552, 120, 1},
        {18668, -181310, 209097, -12467, -16408, 120, 1},
        {18711, -181069, 209698, -12467, -24792, 120, 1},
        {18668, -180228, 209744, -12467, 25920, 120, 1}
    };
    // @formatter:on

    public HallOfErosionDefence() {
        addStartNpc(MOUTHOFEKIMUS);
        addTalkId(MOUTHOFEKIMUS);
        addStartNpc(TUMOR_DEAD);
        addTalkId(TUMOR_DEAD);

        addSpawnId(NOTMOVE);

        addAggroRangeEnterId(18668);

        addKillId(TUMOR_ALIVE);
        addKillId(SEED);
        addKillId(18711);
    }

    private void teleportPlayer(Player player, int[] coords, int instanceId) {
        player.setInstanceId(instanceId);
        player.teleToLocation(coords[0], coords[1], coords[2]);
    }

    private boolean checkConditions(Player player) {
        if (player.isGM()) {
            return true;
        }

        final Party party = player.getParty();
        if (party == null) {
            player.tell(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);
            return false;
        }

        if (party.getLeader() != player) {
            player.tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            return false;
        }

        final CommandChannel channel = party.getCommandChannel();
        if (channel == null) {
            player.tell(MessageKey.YOU_CANNOT_ENTER_BECAUSE_YOU_ARE_NOT_ASSOCIATED_WITH_THE_CURRENT_COMMAND_CHANNEL);
            return false;
        }

        if (channel.getLeader() != player) {
            player.tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            return false;
        }

        if ((party.getCommandChannel().getMemberCount() < GraciaSeedsConfig.EROSION_DEFENCE_MIN_PLAYERS)
                || (party.getCommandChannel().getMemberCount()
                        > GraciaSeedsConfig.EROSION_DEFENCE_MAX_PLAYERS)) // 18 27
        {
            EntryRefusals.tell(
                    player,
                    party.getCommandChannel(),
                    MessageShown.of(MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY));
            return false;
        }

        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            party.getCommandChannel().collectMembers(members);
            for (Player partyMember : members) {
                if ((partyMember.getLevel() < 75) || (partyMember.getLevel() > 85)) {
                    final MessageShownBuilder sm = MessageShown.builder(
                            MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY);
                    sm.player(partyMember.getAppearance().getVisibleName());
                    EntryRefusals.tell(player, party.getCommandChannel(), sm.build());
                    return false;
                }

                if (!LocationUtil.checkIfInRange(1000, player, partyMember, true)) {
                    final MessageShownBuilder sm = MessageShown.builder(
                            MessageKey.C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_THEREFORE_IT_CANNOT_BE_PROCESSED);
                    sm.player(partyMember.getAppearance().getVisibleName());
                    EntryRefusals.tell(player, party.getCommandChannel(), sm.build());
                    return false;
                }

                final Long reentertime = InstanceManager.getInstance().getInstanceTime(partyMember, INSTANCEID);
                if (ClockBridge.wallMillis() < reentertime) {
                    final MessageShownBuilder sm = MessageShown.builder(MessageKey.C1_MAY_NOT_RE_ENTER_YET);
                    sm.player(partyMember.getAppearance().getVisibleName());
                    EntryRefusals.tell(player, party.getCommandChannel(), sm.build());
                    return false;
                }

                final QuestState qs = partyMember.getQuestState(Q00697_DefendTheHallOfErosion.class.getSimpleName());
                if ((qs == null) || !qs.isCond(1)) {
                    final MessageShownBuilder sm = MessageShown.builder(
                            MessageKey.C1_S_QUEST_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED);
                    sm.player(partyMember.getAppearance().getVisibleName());
                    EntryRefusals.tell(player, player.getParty().getCommandChannel(), sm.build());
                    return false;
                }
            }
        }

        return true;
    }

    protected void enterInstance(Player player, int[] coords) {
        InstanceWorld world = InstanceManager.getInstance().getPlayerWorld(player);
        if (world != null) {
            if (!(world instanceof HEDWorld)) {
                player.tell(MessageKey.IN_ANOTHER_INSTANCE_ZONE);
                return;
            }

            teleportPlayer(player, coords, world.getInstanceId());
            return;
        }

        if (checkConditions(player)) {
            world = new HEDWorld();
            world.setInstance(InstanceManager.getInstance().createDynamicInstance(INSTANCEID));
            ((HEDWorld) world).setStartTime(ClockBridge.gameMillis());
            InstanceManager.getInstance().addWorld(world);
            log.info(
                    "Hall Of Erosion Defence started {} Instance: {} created by player: {}",
                    INSTANCEID,
                    world.getInstanceId(),
                    player.getName());
            if (player.isInParty()) {
                final Party party = player.getParty();
                final AbstractPlayerGroup group = party.isInCommandChannel() ? party.getCommandChannel() : party;
                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    group.collectMembers(members);
                    for (Player partyMember : members) {
                        teleportPlayer(partyMember, coords, world.getInstanceId());
                        world.addAllowed(partyMember);
                    }
                }
            } else {
                teleportPlayer(player, coords, world.getInstanceId());
                world.addAllowed(player);
            }

            // From the beginning: who leaves before the end has had their run too.
            Reentries.lockAll(world);
            ((HEDWorld) world)
                    .setFinishTask(WorldPartition.loop()
                            .schedule(new FinishTask((HEDWorld) world), 20 * 60000, TimeUnit.MILLISECONDS));
            runTumors((HEDWorld) world);
        }
    }

    protected void runTumors(HEDWorld world) {
        for (int[] spawn : ROOMS_MOBS) {
            for (int i = 0; i < spawn[6]; i++) {
                final Attackable npc = addSpawn(
                                spawn[0],
                                spawn[1],
                                spawn[2],
                                spawn[3],
                                spawn[4],
                                false,
                                0,
                                false,
                                world.getInstanceId())
                        .asAttackable();
                npc.getSpawn().setRespawnDelay(spawn[5]);
                npc.getSpawn().setAmount(1);
                if (spawn[5] > 0) {
                    npc.getSpawn().startRespawn();
                } else {
                    npc.getSpawn().stopRespawn();
                }

                if (ArrayUtils.contains(MONSTERS, spawn[0])) {
                    world.undead.add(npc);
                }
            }
        }

        for (int[] spawn : TUMOR_DEAD_SPAWN) {
            for (int i = 0; i < spawn[6]; i++) {
                final Npc npc = addSpawn(
                        spawn[0], spawn[1], spawn[2], spawn[3], spawn[4], false, 0, false, world.getInstanceId());
                world.addDeadTumors(npc);
                WorldPartition.loop().schedule(new RegenerationCoffinSpawn(npc, world), 1000, TimeUnit.MILLISECONDS);
            }
        }

        for (int[] spawn : SEEDS_SPAWN) {
            for (int i = 0; i < spawn[6]; i++) {
                final QuestGuard seed = (QuestGuard) addSpawn(
                        spawn[0], spawn[1], spawn[2], spawn[3], spawn[4], false, 0, false, world.getInstanceId());
                seed.setPassive(true);
                world.seeds.add(seed);
            }
        }
        keepMarching(world);

        WorldPartition.loop()
                .schedule(
                        () -> {
                            if (!world.isOver()) {
                                stopDeadTumors(world);
                                for (int[] spawn : TUMOR_ALIVE_SPAWN) {
                                    for (int i = 0; i < spawn[6]; i++) {
                                        final Npc npc = addSpawn(
                                                spawn[0],
                                                spawn[1],
                                                spawn[2],
                                                spawn[3],
                                                spawn[4],
                                                false,
                                                0,
                                                false,
                                                world.getInstanceId());
                                        callUndead(world, npc);
                                    }
                                }

                                tell(
                                        world,
                                        ScreenLineShown.of(
                                                NpcStringId
                                                        .THE_TUMOR_INSIDE_S1_HAS_COMPLETELY_REVIVED_NRECOVERED_NEARBY_UNDEAD_ARE_SWARMING_TOWARD_SEED_OF_LIFE,
                                                Duration.ofSeconds(8)));
                            }
                        },
                        180 * 1000,
                        TimeUnit.MILLISECONDS);
        tell(
                world,
                ScreenLineShown.of(
                        NpcStringId.YOU_CAN_HEAR_THE_UNDEAD_OF_EKIMUS_RUSHING_TOWARD_YOU_S1_S2_IT_HAS_NOW_BEGUN,
                        Duration.ofSeconds(8)));
    }

    private void keepMarching(HEDWorld world) {
        if (!world.isOver()) {
            world.marches.goOn();
            WorldPartition.loop().schedule(() -> keepMarching(world), 1, TimeUnit.SECONDS);
        }
    }

    /** While the tumor lives it calls again and again. */
    private void callUndead(HEDWorld world, Npc tumor) {
        if (world.isOver() || tumor.isDead()) {
            return;
        }

        final Npc seed = Collections.min(world.seeds, Comparator.comparingDouble(tumor::calculateDistance2D));
        final String route = ROUTE_TO_SEED + (world.seeds.indexOf(seed) + 1);
        world.undead.stream()
                .filter(npc -> !npc.isDead() && npc.isSpawned() && !world.marches.includes(npc))
                .sorted(Comparator.comparingDouble(tumor::calculateDistance2D))
                .takeWhile(npc -> npc.isInsideRadius2D(tumor, ROOM_OF_A_TUMOR))
                .limit(GraciaSeedsConfig.EROSION_DEFENCE_UNDEAD)
                .toList()
                .forEach(npc -> world.marches.send(npc, seed, tumor, route));
        WorldPartition.loop()
                .schedule(
                        () -> callUndead(world, tumor),
                        GraciaSeedsConfig.EROSION_DEFENCE_UNDEAD_INTERVAL,
                        TimeUnit.SECONDS);
    }

    protected void stopDeadTumors(HEDWorld world) {
        if (!world.isDeadTumorsEmpty()) {
            for (Npc npc : world.getDeadTumors()) {
                if (npc != null) {
                    npc.deleteMe();
                }
            }
        }

        world.clearDeadTumors();
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        final InstanceWorld tmpworld = InstanceManager.getInstance().getPlayerWorld(player);
        if (tmpworld instanceof HEDWorld) {
            final HEDWorld world = (HEDWorld) tmpworld;
            if (event.startsWith("warp")) {
                final Party party = player.getParty();
                if ((party == null)
                        || (party.getLeader() != player)
                        || (world.getParameters().getInt("tag", 0) <= 0)) {
                    return null;
                }

                // The page of a dead tumor stays open after it has revived, with no other tumor dead.
                if ((world.getDeadTumorsCount() == 0) || !Items.charge(ItemProcessType.FEE, player, 13797, 1, player)) {
                    return null;
                }

                final Location loc = world.getDeadTumorsAt(getRandom(world.getDeadTumorsCount()))
                        .getLocation();
                if (loc != null) {
                    tell(
                            world,
                            ScreenLineShown.of(
                                    NpcStringId
                                            .S1_S_PARTY_HAS_MOVED_TO_A_DIFFERENT_LOCATION_THROUGH_THE_CRACK_IN_THE_TUMOR,
                                    Duration.ofSeconds(8)));
                    try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                        party.collectMembers(members);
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
        if (npc.getId() == MOUTHOFEKIMUS) {
            enterInstance(player, ENTER_TELEPORT);
            return "";
        }

        return "";
    }

    @Override
    public void onAggroRangeEnter(Npc npc, Player player, boolean isSummon) {
        final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(npc);
        if (tmpworld instanceof HEDWorld) {
            final HEDWorld world = (HEDWorld) tmpworld;
            if (npc.getId() == 18668) {
                for (int i = 0; i < getRandom(1, 4); i++) {
                    addSpawn(getRandomEntry(MONSTERS), npc.getLocation(), world.getInstanceId());
                }

                npc.deleteMe();
            }
        }
    }

    @Override
    public void onSpawn(Npc npc) {
        if (ArrayUtils.contains(NOTMOVE, npc.getId())) {
            npc.setRandomWalking(false);
            npc.setImmobilized(true);
        }

        final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(npc);
        if (tmpworld instanceof HEDWorld) {
            final HEDWorld world = (HEDWorld) tmpworld;
            if (npc.getId() == TUMOR_DEAD) {
                final int tag = world.getParameters().getInt("tag", -1);
                world.setParameter("tag", tag + 1);
            }
        }
    }

    @Override
    public void onKill(Npc npc, Player player, boolean isSummon) {
        final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(npc);
        if (tmpworld instanceof HEDWorld) {
            final HEDWorld world = (HEDWorld) tmpworld;
            if (npc.getId() == TUMOR_ALIVE) {
                npc.dropItem(player, 13797, getRandom(2, 5));
                npc.deleteMe();
                world.marches.callBack(npc);
                notifyTumorDeath(npc, world);
                final Npc deadTumor = addSpawn(TUMOR_DEAD, npc.getLocation(), world.getInstanceId());
                world.addDeadTumors(deadTumor);
                tell(
                        world,
                        ScreenLineShown.of(
                                NpcStringId
                                        .THE_TUMOR_INSIDE_S1_HAS_BEEN_DESTROYED_NTHE_NEARBY_UNDEAD_THAT_WERE_ATTACKING_SEED_OF_LIFE_START_LOSING_THEIR_ENERGY_AND_RUN_AWAY,
                                Duration.ofSeconds(8)));
                WorldPartition.loop()
                        .schedule(
                                () -> {
                                    if (world.isOver()) {
                                        return;
                                    }

                                    world.removeDeadTumors(deadTumor);
                                    deadTumor.deleteMe();
                                    final Npc tumor =
                                            addSpawn(TUMOR_ALIVE, deadTumor.getLocation(), world.getInstanceId());
                                    callUndead(world, tumor);
                                    tell(
                                            world,
                                            ScreenLineShown.of(
                                                    NpcStringId
                                                            .THE_TUMOR_INSIDE_S1_HAS_COMPLETELY_REVIVED_NRECOVERED_NEARBY_UNDEAD_ARE_SWARMING_TOWARD_SEED_OF_LIFE,
                                                    Duration.ofSeconds(8)));
                                },
                                world.tumorRespawnTime,
                                TimeUnit.MILLISECONDS);
            }

            if (npc.getId() == 18711) {
                world.tumorRespawnTime += 5 * 1000;
            }

            // A seed is killed by the undead, never by a player.
            if (npc.getId() == SEED) {
                conquestConclusion(world);
            }
        }
    }

    private void notifyTumorDeath(Npc npc, HEDWorld world) {
        world.tumorKillCount++;
        if ((world.tumorKillCount == 4) && !world.soulwagonSpawned) {
            world.soulwagonSpawned = true;
            final Npc soul = addSpawn(25636, npc.getLocation(), world.getInstanceId());
            soul.say(ChatType.SHOUT, NpcStringId.HA_HA_HA);
        }
    }

    private class RegenerationCoffinSpawn implements Runnable {
        private final Npc npc;
        private final HEDWorld world;

        public RegenerationCoffinSpawn(Npc npc, HEDWorld world) {
            this.npc = npc;
            this.world = world;
        }

        @Override
        public void run() {
            if (world.isOver()) {
                return;
            }

            for (int i = 0; i < 4; i++) {
                final Npc worm = addSpawn(18709, npc.getLocation(), world.getInstanceId());
                world.addDeadTumors(worm);
            }
        }
    }

    class FinishTask implements Runnable {
        private final HEDWorld world;

        FinishTask(HEDWorld world) {
            this.world = world;
        }

        @Override
        public void run() {
            if (!world.ended) {
                world.end();
                final Instance inst = InstanceManager.getInstance().getInstance(world.getInstanceId());
                if (inst != null) {
                    // One that everybody has left was not defended.
                    if (inst.getPlayerCount() > 0) {
                        SeedOfInfinityManager.notifyHoEDefSuccess();
                    }

                    for (Player player : world.getAllowed()) {
                        if (player.getInstanceId() == world.getInstanceId()) {
                            final QuestState qs =
                                    player.getQuestState(Q00697_DefendTheHallOfErosion.class.getSimpleName());
                            if ((qs != null) && qs.isCond(1)) {
                                qs.set("defenceDone", 1);
                            }
                        }
                    }

                    tell(
                            world,
                            ScreenLineShown.of(
                                    NpcStringId
                                            .CONGRATULATIONS_YOU_HAVE_SUCCEEDED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE,
                                    Duration.ofSeconds(8)));
                    inst.removeNpcs();
                    if (inst.getPlayerCount() == 0) {
                        inst.setDuration(5 * 60000);
                    } else {
                        inst.setDuration(5 * 60000);
                        inst.setEmptyDestroyTime(5 * 60000);
                    }
                }
            }
        }
    }

    private void conquestConclusion(HEDWorld world) {
        if (world.getFinishTask() != null) {
            world.getFinishTask().cancel(false);
            world.setFinishTask(null);
        }

        tell(
                world,
                ScreenLineShown.of(
                        NpcStringId.YOU_HAVE_FAILED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE, Duration.ofSeconds(8)));
        world.end();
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

    private void tell(HEDWorld world, ViewEvent event) {
        for (Player player : world.getAllowed()) {
            if ((player != null) && player.isOnline() && (player.getInstanceId() == world.getInstanceId())) {
                player.tell(event);
            }
        }
    }
}
