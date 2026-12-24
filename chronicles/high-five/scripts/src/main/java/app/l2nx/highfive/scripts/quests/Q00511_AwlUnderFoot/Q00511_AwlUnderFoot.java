/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.quests.Q00511_AwlUnderFoot;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.RaidBoss;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.LocationUtil;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ArrayUtils;

/**
 * Awl Under Foot (511)
 * @author Gigiikun
 */
@Slf4j
public class Q00511_AwlUnderFoot extends Quest {
    @SingleWriter
    protected class FAUWorld extends InstanceWorld {}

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

    private class spawnRaid implements Runnable {
        private final FAUWorld world;

        public spawnRaid(FAUWorld world) {
            this.world = world;
        }

        @Override
        public void run() {
            try {
                int spawnId;
                if (world.getStatus() == 0) {
                    spawnId = getRandomEntry(RAIDS1);
                } else if (world.getStatus() == 1) {
                    spawnId = getRandomEntry(RAIDS2);
                } else {
                    spawnId = getRandomEntry(RAIDS3);
                }

                final Npc raid = addSpawn(spawnId, 53319, 245814, -6576, 0, false, 0, false, world.getInstanceId());
                if (raid instanceof RaidBoss) {
                    ((RaidBoss) raid).setUseRaidCurse(false);
                }
            } catch (Exception e) {
                log.warn("Fortress AwlUnderFoot Raid Spawn error", e);
            }
        }
    }

    private static final boolean DEBUG = false;
    private static final long REENTERTIME = 14400000;

    private static final long RAID_SPAWN_DELAY = 120000;

    private final Map<Integer, FortDungeon> fortDungeons = new HashMap<>(21);

    // QUEST ITEMS
    private static final int DL_MARK = 9797;

    // REWARDS
    private static final int KNIGHT_EPALUETTE = 9912;

    // MONSTER TO KILL -- Only last 3 Raids (lvl ordered) give DL_MARK
    protected static final int[] RAIDS1 = {25572, 25575, 25578};
    protected static final int[] RAIDS2 = {25579, 25582, 25585, 25588};
    protected static final int[] RAIDS3 = {25589, 25592, 25593};

    // Skill
    private static final SkillHolder RAID_CURSE = new SkillHolder(5456, 1);

    public Q00511_AwlUnderFoot() {
        super(511);
        fortDungeons.put(35666, new FortDungeon(22));
        fortDungeons.put(35698, new FortDungeon(23));
        fortDungeons.put(35735, new FortDungeon(24));
        fortDungeons.put(35767, new FortDungeon(25));
        fortDungeons.put(35804, new FortDungeon(26));
        fortDungeons.put(35835, new FortDungeon(27));
        fortDungeons.put(35867, new FortDungeon(28));
        fortDungeons.put(35904, new FortDungeon(29));
        fortDungeons.put(35936, new FortDungeon(30));
        fortDungeons.put(35974, new FortDungeon(31));
        fortDungeons.put(36011, new FortDungeon(32));
        fortDungeons.put(36043, new FortDungeon(33));
        fortDungeons.put(36081, new FortDungeon(34));
        fortDungeons.put(36118, new FortDungeon(35));
        fortDungeons.put(36149, new FortDungeon(36));
        fortDungeons.put(36181, new FortDungeon(37));
        fortDungeons.put(36219, new FortDungeon(38));
        fortDungeons.put(36257, new FortDungeon(39));
        fortDungeons.put(36294, new FortDungeon(40));
        fortDungeons.put(36326, new FortDungeon(41));
        fortDungeons.put(36364, new FortDungeon(42));

        for (int i : fortDungeons.keySet()) {
            addStartNpc(i);
            addTalkId(i);
        }

        addKillId(RAIDS1);
        addKillId(RAIDS2);
        addKillId(RAIDS3);

        for (int i = 25572; i <= 25595; i++) {
            addAttackId(i);
        }
    }

    private String checkConditions(Player player) {
        if (DEBUG) {
            return null;
        }

        final Party party = player.getParty();
        if (party == null) {
            return "FortressWarden-03.htm";
        }

        if (party.getLeader() != player) {
            return getHtm(player, "FortressWarden-04.htm")
                    .replace("%leader%", party.getLeader().getName());
        }

        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            party.collectMembers(members);
            for (Player partyMember : members) {
                final QuestState qs = getQuestState(partyMember, false);
                if ((qs == null) || (qs.getCond() < 1)) {
                    return getHtm(player, "FortressWarden-05.htm").replace("%player%", partyMember.getName());
                }

                if (!LocationUtil.checkIfInRange(1000, player, partyMember, true)) {
                    return getHtm(player, "FortressWarden-06.htm").replace("%player%", partyMember.getName());
                }
            }
        }

        return null;
    }

    private String checkFortCondition(Player player, Npc npc, boolean isEnter) {
        final Fort fortress = npc.getFort();
        final FortDungeon dungeon = fortDungeons.get(npc.getId());
        if ((player == null) || (fortress == null) || (dungeon == null)) {
            return "FortressWarden-01.htm";
        }

        if ((player.getClan() == null) || (player.getClan().getFortId() != fortress.getResidenceId())) {
            return "FortressWarden-01.htm";
        } else if (fortress.getFortState() == 0) {
            return "FortressWarden-02a.htm";
        } else if (fortress.getFortState() == 2) {
            return "FortressWarden-02b.htm";
        } else if (isEnter && (dungeon.getReEnterTime() > ClockBridge.wallMillis())) {
            return "FortressWarden-07.htm";
        }

        final Party party = player.getParty();
        if (party == null) {
            return "FortressWarden-03.htm";
        }

        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            party.collectMembers(members);
            for (Player partyMember : members) {
                if ((partyMember.getClan() == null)
                        || (partyMember.getClan().getFortId() == 0)
                        || (partyMember.getClan().getFortId() != fortress.getResidenceId())) {
                    return getHtm(player, "FortressWarden-05.htm").replace("%player%", partyMember.getName());
                }
            }
        }

        return null;
    }

    protected String enterInstance(Player player, int[] coords, FortDungeon dungeon, String retValue) {
        // check for existing instances for this player
        InstanceWorld world = InstanceManager.getInstance().getPlayerWorld(player);

        // existing instance
        if (world != null) {
            if (!(world instanceof FAUWorld)) {
                player.tell(MessageKey.IN_ANOTHER_INSTANCE_ZONE);
                return "";
            }

            teleportPlayer(player, coords, world.getInstanceId());
            return "";
        }

        // New instance
        if (retValue != null) {
            return retValue;
        }

        final String ret = checkConditions(player);
        if (ret != null) {
            return ret;
        }

        final Party party = player.getParty();
        world = new FAUWorld();
        final Instance instance = InstanceManager.getInstance().createDynamicInstance(dungeon.getInstanceId());
        world.setInstance(instance);
        instance.setExitLoc(new Location(player));
        dungeon.setReEnterTime(ClockBridge.wallMillis() + REENTERTIME);
        InstanceManager.getInstance().addWorld(world);
        final int instanceId = world.getInstanceId();
        log.info(
                "Fortress AwlUnderFoot started {} Instance: {} created by player: {}",
                dungeon.getInstanceId(),
                instanceId,
                player.getName());
        WorldPartition.loop().schedule(new spawnRaid((FAUWorld) world), RAID_SPAWN_DELAY, TimeUnit.MILLISECONDS);

        // teleport players
        if (player.getParty() == null) {
            teleportPlayer(player, coords, instanceId);
            world.addAllowed(player);
        } else {
            try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                party.collectMembers(members);
                for (Player partyMember : members) {
                    teleportPlayer(partyMember, coords, instanceId);
                    world.addAllowed(partyMember);
                    getQuestState(partyMember, true);
                }
            }
        }

        return getHtm(player, "FortressWarden-08.htm")
                .replace("%clan%", player.getClan().getName());
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        final String htmltext = event;
        if (event.equalsIgnoreCase("enter")) {
            final int[] tele = new int[3];
            tele[0] = 53322;
            tele[1] = 246380;
            tele[2] = -6580;
            return enterInstance(player, tele, fortDungeons.get(npc.getId()), checkFortCondition(player, npc, true));
        }

        final QuestState qs = getQuestState(player, true);
        if (event.equalsIgnoreCase("FortressWarden-10.htm")) {
            if (qs.isCond(0)) {
                qs.startQuest();
            }
        } else if (event.equalsIgnoreCase("FortressWarden-15.htm")) {
            qs.exitQuest(true, true);
        }

        return htmltext;
    }

    @Override
    public void onAttack(Npc npc, Player player, int damage, boolean isSummon) {
        final Playable attacker = (isSummon ? player.getSummon() : player);
        if ((attacker.getLevel() - npc.getLevel()) >= 9) {
            if ((attacker.getBuffCount() > 0) || (attacker.getDanceCount() > 0)) {
                npc.setTarget(attacker);
                npc.doSimultaneousCast(RAID_CURSE.getSkill());
            } else if (player.getParty() != null) {
                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    player.getParty().collectMembers(members);
                    for (Player pmember : members) {
                        if ((pmember.getBuffCount() > 0) || (pmember.getDanceCount() > 0)) {
                            npc.setTarget(pmember);
                            npc.doSimultaneousCast(RAID_CURSE.getSkill());
                        }
                    }
                }
            }
        }
    }

    @Override
    public void onKill(Npc npc, Player player, boolean isSummon) {
        final InstanceWorld tmpworld = InstanceManager.getInstance().getWorld(npc);
        if (tmpworld instanceof FAUWorld) {
            final FAUWorld world = (FAUWorld) tmpworld;
            if (ArrayUtils.contains(RAIDS3, npc.getId())) {
                final Party party = player.getParty();
                if (party != null) {
                    try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                        party.collectMembers(members);
                        for (Player pl : members) {
                            // Whoever was called into the party later has not fought here.
                            if (world.isAllowed(pl) && (pl.getInstanceId() == world.getInstanceId())) {
                                rewardPlayer(pl);
                            }
                        }
                    }
                } else {
                    rewardPlayer(player);
                }

                final Instance instanceObj = InstanceManager.getInstance().getInstance(world.getInstanceId());
                instanceObj.setDuration(360000);
                instanceObj.removeNpcs();
            } else {
                world.incStatus();
                WorldPartition.loop().schedule(new spawnRaid(world), RAID_SPAWN_DELAY, TimeUnit.MILLISECONDS);
            }
        }
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        final String ret = checkFortCondition(player, npc, false);
        if (ret != null) {
            return ret;
        }

        final QuestState qs = getQuestState(player, true);
        String htmltext = getNoQuestMsg(player);
        if (qs != null) {
            final int npcId = npc.getId();
            final int cond = qs.getCond();
            if (fortDungeons.containsKey(npcId) && (cond == 0)) {
                if (player.getLevel() >= 60) {
                    htmltext = "FortressWarden-09.htm";
                } else {
                    htmltext = "FortressWarden-00.htm";
                    qs.exitQuest(true);
                }
            } else if (fortDungeons.containsKey(npcId) && (cond > 0) && (qs.getState() == State.STARTED)) {
                final long count = getQuestItemsCount(player, DL_MARK);
                if ((cond == 1) && (count > 0)) {
                    htmltext = "FortressWarden-14.htm";
                    takeItems(player, DL_MARK, -1);
                    rewardItems(player, KNIGHT_EPALUETTE, count);
                } else if ((cond == 1) && (count == 0)) {
                    htmltext = "FortressWarden-10.htm";
                }
            }
        }

        return htmltext;
    }

    private void rewardPlayer(Player player) {
        final QuestState qs = getQuestState(player, false);
        if ((qs != null) && qs.isCond(1)) {
            collectItems(player, DL_MARK, 140);
            playSound(player, QuestSound.ITEMSOUND_QUEST_ITEMGET);
        }
    }

    private void teleportPlayer(Player player, int[] coords, int instanceId) {
        player.setInstanceId(instanceId);
        player.teleToLocation(coords[0], coords[1], coords[2]);
    }
}
