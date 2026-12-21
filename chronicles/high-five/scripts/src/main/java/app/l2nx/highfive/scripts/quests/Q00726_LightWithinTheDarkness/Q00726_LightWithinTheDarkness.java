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
package app.l2nx.highfive.scripts.quests.Q00726_LightWithinTheDarkness;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowScreenMessage;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.scripts.quests.Q00727_HopeWithinTheDarkness.Q00727_HopeWithinTheDarkness;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import lombok.Getter;
import lombok.Setter;

public class Q00726_LightWithinTheDarkness extends Quest {
    @SingleWriter
    protected class PAWORLD extends InstanceWorld {}

    public static class FortDungeon {
        private final int INSTANCEID;

        @Getter
        @Setter
        private long reEnterTime = 0;

        public FortDungeon(int iId) {
            INSTANCEID = iId;
        }

        public int getInstanceId() {
            return INSTANCEID;
        }
    }

    private static int KNIGHTS_EPAULETTE = 9912;

    private static final int SEDUCED_KNIGHT = 36562;
    private static final int SEDUCED_RANGER = 36563;
    private static final int SEDUCED_MAGE = 36564;
    private static final int SEDUCED_WARRIOR = 36565;
    private static final int KANADIS_GUIDE1 = 25659;
    private static final int KANADIS_GUIDE2 = 25660;
    private static final int KANADIS_GUIDE3 = 25661;
    private static final int KANADIS_FOLLOWER1 = 25662;
    private static final int KANADIS_FOLLOWER2 = 25663;
    private static final int KANADIS_FOLLOWER3 = 25664;

    private final Map<Integer, FortDungeon> fortDungeons = new HashMap<>(21);

    public Q00726_LightWithinTheDarkness() {
        super(726);
        fortDungeons.put(35666, new FortDungeon(80));
        fortDungeons.put(35698, new FortDungeon(81));
        fortDungeons.put(35735, new FortDungeon(82));
        fortDungeons.put(35767, new FortDungeon(83));
        fortDungeons.put(35804, new FortDungeon(84));
        fortDungeons.put(35835, new FortDungeon(85));
        fortDungeons.put(35867, new FortDungeon(86));
        fortDungeons.put(35904, new FortDungeon(87));
        fortDungeons.put(35936, new FortDungeon(88));
        fortDungeons.put(35974, new FortDungeon(89));
        fortDungeons.put(36011, new FortDungeon(90));
        fortDungeons.put(36043, new FortDungeon(91));
        fortDungeons.put(36081, new FortDungeon(92));
        fortDungeons.put(36118, new FortDungeon(93));
        fortDungeons.put(36149, new FortDungeon(94));
        fortDungeons.put(36181, new FortDungeon(95));
        fortDungeons.put(36219, new FortDungeon(96));
        fortDungeons.put(36257, new FortDungeon(97));
        fortDungeons.put(36294, new FortDungeon(98));
        fortDungeons.put(36326, new FortDungeon(99));
        fortDungeons.put(36364, new FortDungeon(100));

        for (int i : fortDungeons.keySet()) {
            addStartNpc(i);
            addTalkId(i);
        }

        addKillId(KANADIS_GUIDE3);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        final QuestState qs = player.getQuestState(getName());
        if (qs == null) {
            return getNoQuestMsg(player);
        }

        final String htmltext = event;
        if (event.equalsIgnoreCase("FortWarden-04.htm")) {
            qs.set("kanadis", "0");
            qs.startQuest();
        } else if (event.equalsIgnoreCase("reward") && qs.isCond(2) && (qs.getInt("done") == 1)) {
            final String ret = checkFortCondition(player, npc, false);
            if (ret != null) {
                return ret;
            }

            qs.set("done", "0");
            giveItems(player, KNIGHTS_EPAULETTE, 152);
            qs.exitQuest(true, true);
            return null;
        } else if (event.equalsIgnoreCase("enter")) {
            final int[] tele = new int[3];
            tele[0] = 48200;
            tele[1] = -12232;
            tele[2] = -9128;
            return enterInstance(
                    player,
                    "RimPailakaCastle.xml",
                    tele,
                    fortDungeons.get(npc.getId()),
                    checkFortCondition(player, npc, true));
        }

        return htmltext;
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        final String ret = checkFortCondition(player, npc, false);
        if (ret != null) {
            return ret;
        }

        final QuestState qs = getQuestState(player, true);
        final QuestState qs2 = player.getQuestState(Q00727_HopeWithinTheDarkness.class.getSimpleName());
        if (qs2 != null) {
            qs.exitQuest(true);
            return "FortWarden-01b.htm";
        }

        String htmltext = getNoQuestMsg(player);

        switch (qs.getState()) {
            case State.CREATED: {
                if (player.getLevel() >= 70) {
                    htmltext = "FortWarden-01.htm";
                } else {
                    htmltext = "FortWarden-00.htm";
                    qs.exitQuest(true);
                }
                break;
            }
            case State.STARTED: {
                if (qs.getInt("done") == 1) {
                    htmltext = "FortWarden-06.htm";
                } else {
                    htmltext = "FortWarden-05.htm";
                }
                break;
            }
        }

        return htmltext;
    }

    @Override
    public void onKill(Npc npc, Player player, boolean isPet) {
        final Party party = player.getParty();
        if (party == null) {
            return;
        }

        final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(npc);
        if (tmpworld instanceof PAWORLD) {
            final PAWORLD world = (PAWORLD) tmpworld;
            try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                party.collectMembers(members);
                for (Player partymember : members) {
                    final QuestState qs = partymember.getQuestState(getName());
                    if ((qs != null)
                            && qs.isCond(1)
                            && (npc.getId() == KANADIS_GUIDE3)
                            && !partymember.isDead()
                            && partymember.isInsideRadius3D(npc, 1000)) {
                        if (qs.getInt("kanadis") == 0) {
                            qs.set("kanadis", "1");
                        } else {
                            qs.set("done", "1");
                            qs.setCond(2, true);
                            final Instance instanceObj =
                                    InstanceManager.getInstance().getInstance(world.getInstanceId());
                            instanceObj.setDuration(360000);
                            instanceObj.removeNpcs();
                        }
                    }
                }
            }
        }
    }

    protected String enterInstance(Player player, String template, int[] coords, FortDungeon dungeon, String retValue) {
        InstanceWorld world = InstanceManager.getInstance().getPlayerWorld(player);
        if (world != null) {
            if (!(world instanceof PAWORLD)) {
                player.sendPacket(
                        SystemMessageId
                                .YOU_HAVE_ENTERED_ANOTHER_INSTANCE_ZONE_THEREFORE_YOU_CANNOT_ENTER_CORRESPONDING_DUNGEON);
                return "";
            }

            teleportPlayer(player, coords, world.getInstanceId());
            return "";
        }

        if (retValue != null) {
            return retValue;
        }

        final String ret = checkConditions(player);
        if (ret != null) {
            return ret;
        }

        final Party party = player.getParty();
        world = new PAWORLD();
        final Instance instance = InstanceManager.getInstance().createDynamicInstance(dungeon.getInstanceId());
        world.setInstance(instance);
        instance.setExitLoc(new Location(player));
        dungeon.setReEnterTime(ClockBridge.wallMillis() + 14400000);
        InstanceManager.getInstance().addWorld(world);
        WorldPartition.loop().schedule(new spawnNpcs((PAWORLD) world), 10000, TimeUnit.MILLISECONDS);
        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            party.collectMembers(members);
            for (Player partyMember : members) {
                teleportPlayer(partyMember, coords, world.getInstanceId());
                world.addAllowed(partyMember);
                if (partyMember.getQuestState(getName()) == null) {
                    newQuestState(partyMember);
                }
            }
        }

        return "";
    }

    private void teleportPlayer(Player player, int[] coords, int instanceId) {
        player.setInstanceId(instanceId);
        player.teleToLocation(coords[0], coords[1], coords[2]);
    }

    private String checkConditions(Player player) {
        final Party party = player.getParty();
        if (party == null) {
            player.sendPacket(SystemMessageId.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);
            return "FortWarden-10.htm";
        } else if (party.getLeader() != player) {
            player.sendPacket(SystemMessageId.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            return null;
        }

        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            party.collectMembers(members);
            for (Player partymember : members) {
                if (!partymember.isInsideRadius3D(player, 1000)) {
                    final SystemMessage sm = new SystemMessage(
                            SystemMessageId
                                    .C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_THEREFORE_IT_CANNOT_BE_PROCESSED);
                    sm.addPcName(partymember);
                    player.sendPacket(sm);
                    return null;
                }

                if (partymember.getLevel() < 70) {
                    final SystemMessage sm = new SystemMessage(
                            SystemMessageId.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY);
                    sm.addPcName(partymember);
                    player.sendPacket(sm);
                    return null;
                }
            }
        }

        return null;
    }

    private String checkFortCondition(Player player, Npc npc, boolean isEnter) {
        final Fort fort = npc.getFort();
        final FortDungeon dungeon = fortDungeons.get(npc.getId());
        if ((player == null) || (fort == null) || (dungeon == null)) {
            return "FortWarden-01a.htm";
        }

        if ((player.getClan() == null) || (player.getClan().getFortId() != fort.getResidenceId())) {
            return "FortWarden-01.htm";
        } else if (fort.getFortState() == 0) {
            return "FortWarden-07.htm";
        } else if (fort.getFortState() == 2) {
            return "FortWarden-08.htm";
        } else if (isEnter && (dungeon.getReEnterTime() > ClockBridge.wallMillis())) {
            return "FortWarden-09.htm";
        }

        final Party party = player.getParty();
        if (party == null) {
            return "FortWarden-10.htm";
        }

        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            party.collectMembers(members);
            for (Player partyMember : members) {
                if ((partyMember.getClan() == null)
                        || (partyMember.getClan().getFortId() == 0)
                        || (partyMember.getClan().getFortId() != fort.getResidenceId())) {
                    return showHtmlFile(player, "FortWarden-11.htm").replace("%player%", partyMember.getName());
                }
            }
        }

        return null;
    }

    protected class spawnNpcs implements Runnable {
        private final PAWORLD world;

        public spawnNpcs(PAWORLD world) {
            this.world = world;
        }

        @Override
        public void run() {
            FirstWave(world);
        }
    }

    protected void FirstWave(PAWORLD world) {
        WorldPartition.loop()
                .schedule(
                        () -> {
                            addSpawn(SEDUCED_KNIGHT, 49384, -12232, -9384, 0, false, 0, false, world.getInstanceId());
                            addSpawn(SEDUCED_RANGER, 49192, -12232, -9384, 0, false, 0, false, world.getInstanceId());
                            addSpawn(SEDUCED_MAGE, 49192, -12456, -9392, 0, false, 0, false, world.getInstanceId());
                            addSpawn(SEDUCED_WARRIOR, 49192, -11992, -9392, 0, false, 0, false, world.getInstanceId());
                            addSpawn(
                                    KANADIS_GUIDE1,
                                    50536,
                                    -12232,
                                    -9384,
                                    32768,
                                    false,
                                    0,
                                    false,
                                    world.getInstanceId());
                            broadCastPacket(world, new ExShowScreenMessage(NpcStringId.BEGIN_STAGE_1, 2, 3000));
                            for (int i = 0; i < 10; i++) {
                                addSpawn(
                                        KANADIS_FOLLOWER1,
                                        50536,
                                        -12232,
                                        -9384,
                                        32768,
                                        false,
                                        0,
                                        false,
                                        world.getInstanceId());
                            }

                            WorldPartition.loop()
                                    .schedule(() -> SecondWave(world), 8 * 60 * 1000, TimeUnit.MILLISECONDS);
                        },
                        10000,
                        TimeUnit.MILLISECONDS);
    }

    protected void SecondWave(PAWORLD world) {
        broadCastPacket(world, new ExShowScreenMessage(NpcStringId.BEGIN_STAGE_2, 2, 3000));
        addSpawn(KANADIS_GUIDE2, 50536, -12232, -9384, 32768, false, 0, false, world.getInstanceId());
        for (int i = 0; i < 10; i++) {
            addSpawn(KANADIS_FOLLOWER2, 50536, -12232, -9384, 32768, false, 0, false, world.getInstanceId());
        }

        WorldPartition.loop().schedule(() -> ThirdWave(world), 8 * 60 * 1000, TimeUnit.MILLISECONDS);
    }

    protected void ThirdWave(PAWORLD world) {
        broadCastPacket(world, new ExShowScreenMessage(NpcStringId.BEGIN_STAGE_3, 2, 3000));
        addSpawn(KANADIS_GUIDE3, 50536, -12232, -9384, 32768, false, 0, false, world.getInstanceId());
        addSpawn(KANADIS_GUIDE3, 50536, -12232, -9384, 32768, false, 0, false, world.getInstanceId());
        for (int i = 0; i < 10; i++) {
            addSpawn(KANADIS_FOLLOWER3, 50536, -12232, -9384, 32768, false, 0, false, world.getInstanceId());
        }
    }

    protected void broadCastPacket(PAWORLD world, ServerPacket packet) {
        for (Player player : world.getAllowed()) {
            if ((player != null) && player.isOnline() && (player.getInstanceId() == world.getInstanceId())) {
                player.sendPacket(packet);
            }
        }
    }
}
