/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Zones.TullyWorkshop;

import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.npc.RaidBossStatus;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.holders.npc.MinionList;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.raidboss.RaidBossSpawnManager;
import app.l2nx.highfive.util.LocationUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tully's Workshop.
 * @author GKR
 */
public class TullyWorkshop extends Script {
    // NPCs
    private static final int AGENT = 32372;
    private static final int CUBE_68 = 32467;
    private static final int DORIAN = 32373;
    private static final int DARION = 25603;
    // private static final int BRIDGE_CONTROLLER = 32468;
    private static final int[] SIN_WARDENS = {22423, 22431};
    private static final int SERVANT_FIRST = 22405;
    private static final int SERVANT_LAST = 22410;
    private static final int TEMENIR = 25600;
    private static final int DRAXIUS = 25601;
    private static final int KIRETCENAH = 25602;

    // 7 for 6th floor and 10 for 8th floor
    private static final int[] DEATH_COUNTS = {7, 10};

    // Them are teleporting players to themselves
    // Master Zelos - 22377, Zelos' Minions - 22378, 22379, Tully's Toy - 22383
    private static final int[] TELEPORTING_MONSTERS = {22377, 22378, 22379, 22383};

    private static final Map<Integer, int[]> TULLY_DOORLIST = new HashMap<>();
    private static final Map<Integer, Location[]> TELE_COORDS = new HashMap<>();

    private int nextServantIdx = 0;
    private int killedFollowersCount = 0;
    private boolean allowServantSpawn = true;
    private boolean allowAgentSpawn = true;
    private boolean allowAgentSpawn_7th = true;
    private boolean is7thFloorAttackBegan = false;

    private final List<Monster> spawnedFollowers = new ArrayList<>();
    private final List<Monster> spawnedFollowerMinions = new ArrayList<>();
    private Npc spawnedAgent = null;

    private final int[][] deathCount = new int[2][4];

    // @formatter:off
    // Format: npcId, x, y, z, heading
    private static final int[][] SPAWNLIST_7TH_FLOOR = {
        {25602, -12528, 279488, -11622, 16384},
        {25600, -12736, 279681, -11622, 0},
        {25601, -12324, 279681, -11622, 32768},
        {25599, -12281, 281497, -11935, 49151},
        {25599, -11903, 281488, -11934, 49151},
        {25599, -11966, 277935, -11936, 16384},
        {25599, -12334, 277935, -11936, 16384},
        {25599, -12739, 277935, -11936, 16384},
        {25599, -13063, 277934, -11936, 16384},
        {25599, -13077, 281506, -11935, 49151},
        {25599, -12738, 281503, -11935, 49151},
        {25597, -11599, 281323, -11933, -23808},
        {25597, -11381, 281114, -11934, -23808},
        {25597, -11089, 280819, -11934, -23808},
        {25597, -10818, 280556, -11934, -23808},
        {25597, -10903, 278798, -11934, 25680},
        {25597, -11134, 278558, -11934, 25680},
        {25597, -11413, 278265, -11934, 25680},
        {25597, -11588, 278072, -11935, 25680},
        {25597, -13357, 278058, -11935, 9068},
        {25597, -13617, 278289, -11935, 9068},
        {25597, -13920, 278567, -11935, 9068},
        {25597, -14131, 278778, -11936, 9068},
        {25597, -14184, 280545, -11936, -7548},
        {25597, -13946, 280792, -11936, -7548},
        {25597, -13626, 281105, -11936, -7548},
        {25597, -13386, 281360, -11935, -7548},
        {25598, -10697, 280244, -11936, 32768},
        {25598, -10702, 279926, -11936, 32768},
        {25598, -10722, 279470, -11936, 32768},
        {25598, -10731, 279126, -11936, 32768},
        {25598, -14284, 279140, -11936, 0},
        {25598, -14286, 279464, -11936, 0},
        {25598, -14290, 279909, -11935, 0},
        {25598, -14281, 280229, -11936, 0}
    };

    // Zone ID's for rooms
    private static final int[][] SPAWN_ZONE_DEF = {
        // 6th floor
        {200012, 200013, 200014, 200015},
        // 8th floor
        {200016, 200017, 200018, 200019}
    };

    private static final int[][] AGENT_COORDINATES = {
        // 6th floor room 1
        {-13312, 279172, -13599, -20300},
        // 6th floor room 2
        {-11696, 280208, -13599, 13244},
        // 6th floor room 3
        {-13008, 280496, -13599, 27480},
        // 6th floor room 4
        {-11984, 278880, -13599, -4472},
        // 8th floor room 1
        {-13312, 279172, -10492, -20300},
        // 8th floor room 2
        {-11696, 280208, -10492, 13244},
        // 8th floor room 3
        {-13008, 280496, -10492, 27480},
        // 8th floor room 4
        {-11984, 278880, -10492, -4472}
    };

    private static final int[][] SERVANT_COORDINATES = {
        // 6th floor room 1
        {-13214, 278493, -13601, 0},
        // 6th floor room 2
        {-11727, 280711, -13601, 0},
        // 6th floor room 3
        {-13562, 280175, -13601, 0},
        // 6th floor room 4
        {-11514, 278592, -13601, 0},
        // 8th floor room 1
        {-13370, 278459, -10497, 0},
        // 8th floor room 2
        {-11984, 280894, -10497, 0},
        // 8th floor room 3
        {-14050, 280312, -10497, 0},
        // 8th floor room 4
        {-11559, 278725, -10495, 0}
    };

    private static final int[][] CUBE_68_TELEPORTS = {
        // to 6th floor
        {-12176, 279696, -13596},
        // to 8th floor
        {-12176, 279696, -10492},
        // to roof
        {21935, 243923, 11088}
    };

    static {
        TULLY_DOORLIST.put(18445, new int[] {19260001, 19260002});
        TULLY_DOORLIST.put(18446, new int[] {19260003});
        TULLY_DOORLIST.put(18447, new int[] {19260003, 19260004, 19260005});
        TULLY_DOORLIST.put(18448, new int[] {19260006, 19260007});
        TULLY_DOORLIST.put(18449, new int[] {19260007, 19260008});
        TULLY_DOORLIST.put(18450, new int[] {19260010});
        TULLY_DOORLIST.put(18451, new int[] {19260011, 19260012});
        TULLY_DOORLIST.put(18452, new int[] {19260009, 19260011});
        TULLY_DOORLIST.put(18453, new int[] {19260014, 19260023, 19260013});
        TULLY_DOORLIST.put(18454, new int[] {19260015, 19260023});
        TULLY_DOORLIST.put(18455, new int[] {19260016});
        TULLY_DOORLIST.put(18456, new int[] {19260017, 19260018});
        TULLY_DOORLIST.put(18457, new int[] {19260021, 19260020});
        TULLY_DOORLIST.put(18458, new int[] {19260022});
        TULLY_DOORLIST.put(18459, new int[] {19260018});
        TULLY_DOORLIST.put(18460, new int[] {19260051});
        TULLY_DOORLIST.put(18461, new int[] {19260052});
        // 18455, second instance with x == -14610
        TULLY_DOORLIST.put(99999, new int[] {19260019});

        TELE_COORDS.put(32753, new Location[] {new Location(-12700, 273340, -13600), new Location(0, 0, 0)});
        TELE_COORDS.put(
                32754, new Location[] {new Location(-13246, 275740, -11936), new Location(-12894, 273900, -15296)});
        TELE_COORDS.put(
                32755, new Location[] {new Location(-12798, 273458, -10496), new Location(-12718, 273490, -13600)});
        TELE_COORDS.put(
                32756, new Location[] {new Location(-13500, 275912, -9032), new Location(-13246, 275740, -11936)});
    }
    // @formatter:on

    public TullyWorkshop() {
        addStartNpc(DORIAN);
        addTalkId(DORIAN);

        for (int npcId : TULLY_DOORLIST.keySet()) {
            if (npcId != 99999) {
                addFirstTalkId(npcId);
                addStartNpc(npcId);
                addTalkId(npcId);
            }
        }

        for (int npcId : TELE_COORDS.keySet()) {
            addStartNpc(npcId);
            addTalkId(npcId);
        }

        for (int monsterId : TELEPORTING_MONSTERS) {
            addAttackId(monsterId);
        }

        for (int monsterId : SIN_WARDENS) {
            addKillId(monsterId);
        }

        addStartNpc(AGENT);
        addStartNpc(CUBE_68);
        addTalkId(AGENT);
        addTalkId(CUBE_68);
        addFirstTalkId(AGENT);
        addFirstTalkId(CUBE_68);
        addKillId(TEMENIR);
        addKillId(DRAXIUS);
        addKillId(KIRETCENAH);
        addFactionCallId(TEMENIR);
        addFactionCallId(DRAXIUS);
        addFactionCallId(KIRETCENAH);

        addSpellFinishedId(AGENT);
        addSpellFinishedId(TEMENIR);

        for (int i = SERVANT_FIRST; i <= SERVANT_LAST; i++) {
            addKillId(i);
        }

        for (int i = SERVANT_FIRST; i <= SERVANT_LAST; i++) {
            addSpellFinishedId(i);
        }

        initDeathCounter(0);
        initDeathCounter(1);
    }

    @Override
    public void onActivate() {
        do7thFloorSpawn();
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        final PlayerClass playerClass = player.getPlayerClass();
        final int npcId = npc.getId();
        if (TULLY_DOORLIST.containsKey(npcId)) {
            if (playerClass.equalsOrChildOf(PlayerClass.MAESTRO)) {
                return "doorman-01c.htm";
            }

            return "doorman-01.htm";
        } else if (npcId == AGENT) {
            final Party party = player.getParty();
            if ((party == null) || (party.getLeaderObjectId() != player.getObjectId())) {
                return "32372-01a.htm";
            }

            final int[] roomData = getRoomData(npc);
            if ((roomData[0] < 0) || (roomData[1] < 0)) {
                return "32372-02.htm";
            }

            return "32372-01.htm";
        } else if (npcId == CUBE_68) {
            if (npc.isInsideRadius3D(-12752, 279696, -13596, 100)) {
                return "32467-01.htm";
            } else if (npc.isInsideRadius3D(-12752, 279696, -10492, 100)) {
                return "32467-02.htm";
            }

            return "32467-03.htm";
        }

        return null;
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        String htmltext = event;
        if (event.equalsIgnoreCase("cube_68_spawn")) {
            final Npc spawnedNpc = addSpawn(CUBE_68, -12527, 279714, -11622, 16384, false, 0, false);
            startQuestTimer("cube_68_despawn", 600000, spawnedNpc, null);
        } else if (event.equalsIgnoreCase("end_7th_floor_attack")) {
            do7thFloorDespawn();
        } else if (event.equalsIgnoreCase("start_7th_floor_spawn")) {
            do7thFloorSpawn();
        }

        if (npc == null) {
            return null;
        }

        int npcId = npc.getId();
        if (event.equalsIgnoreCase("close") && TULLY_DOORLIST.containsKey(npcId)) {
            // Second instance of 18455
            if ((npcId == 18455) && (npc.getX() == -14610)) {
                npcId = 99999;
            }

            final int[] doors = TULLY_DOORLIST.get(npcId);
            for (int doorId : doors) {
                Doors.close(DoorData.getInstance().getDoor(doorId));
            }
        }

        if (event.equalsIgnoreCase("despawn_servant") && !npc.isDead()) {
            if ((npc.getAI().getIntention() != Intention.ATTACK)
                    && (npc.getAI().getIntention() != Intention.CAST)
                    && (npc.getCurrentHp() == npc.getMaxHp())) {
                allowServantSpawn = true;
                npc.deleteMe();
            } else {
                startQuestTimer("despawn_servant", 180000, npc, null);
            }
        } else if (event.equalsIgnoreCase("despawn_agent")) {
            allowServantSpawn = true;
            allowAgentSpawn = true;
            npc.deleteMe();
        } else if (event.equalsIgnoreCase("despawn_agent_7")) {
            World.forEachVisibleObjectInRange(npc, Player.class, 300, pl -> {
                if (pl != null) {
                    pl.teleToLocation(-12176, 279696, -10492, true);
                }
            });

            allowAgentSpawn_7th = true;
            spawnedAgent = null;
            npc.deleteMe();
        } else if (event.equalsIgnoreCase("cube_68_despawn")) {
            World.forEachVisibleObjectInRange(npc, Player.class, 500, pl -> {
                if (pl != null) {
                    pl.teleToLocation(-12176, 279696, -10492, true);
                }
            });

            startQuestTimer("start_7th_floor_spawn", 120000, null, null);
            npc.deleteMe();
        }

        if (player == null) {
            return null;
        }

        if (event.equalsIgnoreCase("enter") && (npcId == DORIAN)) {
            final Party party = player.getParty();
            if ((party != null) && (party.getLeaderObjectId() == player.getObjectId())) {
                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    party.collectMembers(members);
                    for (Player partyMember : members) {
                        if (!LocationUtil.checkIfInRange(300, partyMember, npc, true)) {
                            return "32373-02.htm";
                        }
                    }
                }

                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    party.collectMembers(members);
                    for (Player partyMember : members) {
                        partyMember.teleToLocation(-13400, 272827, -15300, true);
                    }
                }

                htmltext = null;
            } else {
                htmltext = "32373-02a.htm";
            }
        } else if (event.equalsIgnoreCase("open") && TULLY_DOORLIST.containsKey(npcId)) {
            // Second instance of 18455
            if ((npcId == 18455) && (npc.getX() == -14610)) {
                npcId = 99999;
            }

            final int[] doors = TULLY_DOORLIST.get(npcId);
            for (int doorId : doors) {
                Doors.open(DoorData.getInstance().getDoor(doorId));
            }

            startQuestTimer("close", 120000, npc, null);
            htmltext = null;
        } else if ((event.equalsIgnoreCase("up") || event.equalsIgnoreCase("down")) && TELE_COORDS.containsKey(npcId)) {
            final int direction = event.equalsIgnoreCase("up") ? 0 : 1;
            final Party party = player.getParty();
            if (party == null) {
                player.tell(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);
            } else if (party.getLeaderObjectId() != player.getObjectId()) {
                player.tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            } else if (!LocationUtil.checkIfInRange(4000, player, npc, true)) {
                player.tell(MessageKey.YOU_ARE_TOO_FAR_FROM_THE_NPC_FOR_THAT_TO_WORK);
            } else {
                final Location loc = TELE_COORDS.get(npcId)[direction];
                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    party.collectMembers(members);
                    for (Player partyMember : members) {
                        if (LocationUtil.checkIfInRange(4000, partyMember, npc, true)) {
                            partyMember.teleToLocation(loc, true);
                        }
                    }
                }
            }

            htmltext = null;
        } else if (npcId == AGENT) {
            if (event.equalsIgnoreCase("tele_to_7th_floor") && !allowAgentSpawn) {
                htmltext = null;
                final Party party = player.getParty();
                if (party == null) {
                    player.teleToLocation(-12501, 281397, -11936);
                    if (allowAgentSpawn_7th) {
                        if (spawnedAgent != null) {
                            spawnedAgent.deleteMe();
                        }

                        spawnedAgent = addSpawn(AGENT, -12527, 279714, -11622, 16384, false, 0, false);
                        allowAgentSpawn_7th = false;
                    }
                } else {
                    if (party.getLeaderObjectId() != player.getObjectId()) {
                        player.tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
                    } else {
                        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                            party.collectMembers(members);
                            for (Player partyMember : members) {
                                if (LocationUtil.checkIfInRange(6000, partyMember, npc, true)) {
                                    partyMember.teleToLocation(-12501, 281397, -11936, true);
                                }
                            }
                        }

                        if (allowAgentSpawn_7th) {
                            if (spawnedAgent != null) {
                                spawnedAgent.deleteMe();
                            }

                            spawnedAgent = addSpawn(AGENT, -12527, 279714, -11622, 16384, false, 0, false);
                            allowAgentSpawn_7th = false;
                        }
                    }
                }
            } else if (event.equalsIgnoreCase("buff") && !allowAgentSpawn_7th) {
                htmltext = null;
                final Party party = player.getParty();
                if (party == null) {
                    if (!LocationUtil.checkIfInRange(400, player, npc, true)) {
                        htmltext = "32372-01b.htm";
                    } else {
                        npc.setTarget(player);
                    }

                    npc.doCast(SkillData.getInstance().getSkill(5526, 1));
                } else {
                    try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                        party.collectMembers(members);
                        for (Player partyMember : members) {
                            if (!LocationUtil.checkIfInRange(400, partyMember, npc, true)) {
                                return "32372-01b.htm";
                            }
                        }
                    }

                    try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                        party.collectMembers(members);
                        for (Player partyMember : members) {
                            npc.setTarget(partyMember);
                            npc.doCast(SkillData.getInstance().getSkill(5526, 1));
                        }
                    }

                    startQuestTimer("despawn_agent_7", 60000, npc, null);
                }
            } else if (event.equalsIgnoreCase("refuse") && !allowAgentSpawn_7th) {
                allowAgentSpawn_7th = true;
                spawnedAgent = null;
                for (Monster monster : spawnedFollowers) {
                    if ((monster != null) && !monster.isDead()) {
                        if (!monster.hasMinions()) {
                            MinionList.spawnMinion(monster, 25596);
                            MinionList.spawnMinion(monster, 25596);
                        }

                        final Player target = player.getParty() == null
                                ? player
                                : player.getParty().getRandomPlayer();
                        if ((target != null) && !target.isDead()) {
                            monster.addDamageHate(target, 0, 999);
                            monster.getAI().setIntentionAttack(target);
                        }
                    }
                }

                if (!is7thFloorAttackBegan) {
                    is7thFloorAttackBegan = true;
                    startQuestTimer("end_7th_floor_attack", 1200000, null, null);
                }

                npc.deleteMe();
            }
        } else if ((npcId == CUBE_68) && event.startsWith("cube68_tp")) {
            htmltext = null;
            final int tpId = Integer.parseInt(event.substring(10));
            final Party party = player.getParty();
            if (party != null) {
                if (!party.isLeader(player)) {
                    player.tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
                } else if (!LocationUtil.checkIfInRange(3000, player, npc, true)) {
                    htmltext = "32467-04.htm";
                } else {
                    try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                        party.collectMembers(members);
                        for (Player partyMember : members) {
                            if (LocationUtil.checkIfInRange(6000, partyMember, npc, true)) {
                                partyMember.teleToLocation(
                                        CUBE_68_TELEPORTS[tpId][0],
                                        CUBE_68_TELEPORTS[tpId][1],
                                        CUBE_68_TELEPORTS[tpId][2],
                                        true);
                            }
                        }
                    }
                }
            } else {
                player.teleToLocation(
                        CUBE_68_TELEPORTS[tpId][0], CUBE_68_TELEPORTS[tpId][1], CUBE_68_TELEPORTS[tpId][2]);
            }
        }

        return htmltext;
    }

    @Override
    public void onAttack(Npc npc, Player attacker, int damage, boolean isSummon, Skill skill) {
        final int npcId = npc.getId();
        if (Arrays.binarySearch(TELEPORTING_MONSTERS, npcId) >= 0) {
            if (Math.abs(npc.getZ() - attacker.getZ()) > 150) {
                npc.asMonster().stopHatingEverybody();
                attacker.teleToLocation(npc.getX() + 50, npc.getY() - 50, npc.getZ());
            }
        } else if (((npcId == TEMENIR) || (npcId == KIRETCENAH)) && spawnedFollowers.contains(npc)) {
            final Monster victim1 = spawnedFollowers.get(1); // TEMENIR
            final Monster victim2 = spawnedFollowers.get(0); // KIRETCENAH
            final Monster actor = spawnedFollowers.get(2); // DRAXIUS
            if ((actor != null) && !actor.isDead()) {
                final double transferringHp = actor.getMaxHp() * 0.0001;
                if ((getRandom(10000) > 1500)
                        && (victim1 != null)
                        && !victim1.isDead()
                        && ((actor.getCurrentHp() - transferringHp) > 1)) {
                    Health.setHp(actor, actor.getCurrentHp() - transferringHp);
                    Health.giveHp(victim1, transferringHp);
                }

                if ((getRandom(10000) > 3000)
                        && (victim2 != null)
                        && !victim2.isDead()
                        && ((actor.getCurrentHp() - transferringHp) > 1)) {
                    Health.setHp(actor, actor.getCurrentHp() - transferringHp);
                    Health.giveHp(victim2, transferringHp);
                }
            }
        }

        if (((npcId == TEMENIR) || (npcId == DRAXIUS)) && spawnedFollowers.contains(npc)) {
            final Monster victim = npcId == TEMENIR ? spawnedFollowers.get(1) : spawnedFollowers.get(2);
            final Monster actor = spawnedFollowers.get(0);
            if ((actor != null) && (victim != null) && !actor.isDead() && !victim.isDead() && (getRandom(1000) > 333)) {
                actor.stopHatingEverybody();
                actor.getAI().setIntentionActive();
                actor.setTarget(victim);
                actor.doCast(SkillData.getInstance().getSkill(4065, 11));
                Health.giveHp(
                        victim,
                        victim.getMaxHp()
                                * 0.03); // FIXME: not retail, it should be done after spell is finished, but it cannot
                // be tracked now
            }
        }
    }

    @Override
    public void onFactionCall(Npc npc, Npc caller, Player attacker, boolean isSummon) {
        final int npcId = npc.getId();
        if ((npcId == TEMENIR) || (npcId == DRAXIUS) || (npcId == KIRETCENAH)) {
            if (!npc.asMonster().hasMinions()) {
                MinionList.spawnMinion(npc.asMonster(), 25596);
                MinionList.spawnMinion(npc.asMonster(), 25596);
            }

            if (!is7thFloorAttackBegan) {
                is7thFloorAttackBegan = true;
                startQuestTimer("end_7th_floor_attack", 1200000, null, null);
                if (spawnedAgent != null) {
                    spawnedAgent.deleteMe();
                    spawnedAgent = null;
                    allowAgentSpawn_7th = true;
                }
            }
        }
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        final int npcId = npc.getId();
        if (Arrays.binarySearch(SIN_WARDENS, npcId) >= 0) {
            final int[] roomData = getRoomData(npc);
            if ((roomData[0] >= 0) && (roomData[1] >= 0)) {
                deathCount[roomData[0]][roomData[1]]++;

                if (allowServantSpawn) {
                    int max = 0;
                    final int floor = roomData[0];
                    int room = -1;
                    for (int i = 0; i < 4; i++) {
                        if (deathCount[floor][i] > max) {
                            max = deathCount[floor][i];
                            room = i;
                        }
                    }

                    if ((room >= 0) && (max >= DEATH_COUNTS[floor])) {
                        final int servantId = SERVANT_FIRST + nextServantIdx + (floor == 1 ? 3 : 0);
                        final int[] coords = coordinatesOf(SERVANT_COORDINATES, floor, room);
                        final Npc spawnedNpc = addSpawn(servantId, coords[0], coords[1], coords[2], 0, false, 0, false);
                        // The room that has called it: its own place may lie outside the zone of the room.
                        spawnedNpc.getVariables().set("floor", floor);
                        spawnedNpc.getVariables().set("room", room);
                        allowServantSpawn = false;
                        startQuestTimer("despawn_servant", 180000, spawnedNpc, null);
                    }
                }
            }
        } else if ((npcId >= SERVANT_FIRST) && (npcId <= SERVANT_LAST)) {
            final int floor = npc.getVariables().getInt("floor", -1);
            final int room = npc.getVariables().getInt("room", -1);
            if ((floor >= 0) && (room >= 0) && allowAgentSpawn) {
                allowServantSpawn = true;
                if (nextServantIdx == 2) {
                    nextServantIdx = 0;
                    initDeathCounter(floor);
                    if (RaidBossSpawnManager.getInstance().getRaidBossStatusId(DARION) == RaidBossStatus.ALIVE) {
                        allowAgentSpawn = false;
                        allowServantSpawn = false;
                        final int[] coords = coordinatesOf(AGENT_COORDINATES, floor, room);
                        final Npc spawnedNpc = addSpawn(AGENT, coords[0], coords[1], coords[2], 0, false, 0, false);
                        startQuestTimer("despawn_agent", 180000, spawnedNpc, null);
                    }
                } else {
                    for (int i = 0; i < 4; i++) {
                        if (i == room) {
                            deathCount[floor][i] = 0;
                        } else {
                            deathCount[floor][i] = (deathCount[floor][i] + 1) * getRandom(3);
                        }
                    }

                    if (getRandom(1000) > 500) {
                        nextServantIdx++;
                    }
                }
            }

            if (((npc.getId() - 22404) == 3) || ((npc.getId() - 22404) == 6)) {
                npc.say(ChatType.NPC_SHOUT, NpcStringId.I_FAILED_PLEASE_FORGIVE_ME_DARION);
            } else {
                npc.say(ChatType.NPC_SHOUT, NpcStringId.S1_I_LL_BE_BACK_DON_T_GET_COMFORTABLE, killer.getName());
            }
        } else if (((npcId == TEMENIR) || (npcId == DRAXIUS) || (npcId == KIRETCENAH))
                && spawnedFollowers.contains(npc)) {
            killedFollowersCount++;
            if (killedFollowersCount >= 3) {
                do7thFloorDespawn();
            }
        }
    }

    @Override
    public void onSpellFinished(Npc npc, Player player, Skill skill) {
        final int npcId = npc.getId();
        final int skillId = skill.getId();
        if ((npcId == AGENT) && (skillId == 5526)) {
            player.teleToLocation(21935, 243923, 11088, true); // to the roof
        } else if ((npcId == TEMENIR) && (skillId == 5331)) {
            if (!npc.isDead()) {
                Health.giveHp(npc, npc.getMaxHp() * 0.005);
            }
        } else if ((npcId >= SERVANT_FIRST) && (npcId <= SERVANT_LAST) && (skillId == 5392)) {
            npc.say(ChatType.NPC_GENERAL, NpcStringId.S1_THANK_YOU_FOR_GIVING_ME_YOUR_LIFE, player.getName());
            final int dmg = (int) (player.getCurrentHp() / (npc.getId() - 22404));
            player.reduceCurrentHp(dmg, null, null);
            Health.setHp(npc, (npc.getCurrentHp() + 10) - (npc.getId() - 22404));
        }
    }

    /** @param coordinates a row for each room, those of the 6th floor first */
    private static int[] coordinatesOf(int[][] coordinates, int floor, int room) {
        return coordinates[(floor * SPAWN_ZONE_DEF[floor].length) + room];
    }

    private int[] getRoomData(Npc npc) {
        final int[] ret = {-1, -1};
        if (npc != null) {
            final Spawn spawn = npc.getSpawn();
            final int x = spawn.getX();
            final int y = spawn.getY();
            final int z = spawn.getZ();
            for (ZoneType zone : ZoneManager.getInstance().getZones(x, y, z)) {
                for (int i = 0; i < 2; i++) {
                    for (int j = 0; j < 4; j++) {
                        if (SPAWN_ZONE_DEF[i][j] == zone.getId()) {
                            ret[0] = i; // 0 - 6th floor, 1 - 8th floor
                            ret[1] = j; // room number: 0 == 1'st and so on
                            return ret;
                        }
                    }
                }
            }
        }

        return ret;
    }

    private void initDeathCounter(int floor) {
        for (int i = 0; i < 4; i++) {
            deathCount[floor][i] = getRandom(DEATH_COUNTS[floor]);
        }
    }

    private void do7thFloorSpawn() {
        killedFollowersCount = 0;
        is7thFloorAttackBegan = false;
        for (int[] data : SPAWNLIST_7TH_FLOOR) {
            final Monster monster = addSpawn(data[0], data[1], data[2], data[3], data[4], false, 0, false)
                    .asMonster();
            if ((data[0] == TEMENIR) || (data[0] == DRAXIUS) || (data[0] == KIRETCENAH)) {
                spawnedFollowers.add(monster);
            } else {
                spawnedFollowerMinions.add(monster);
            }
        }
    }

    private void do7thFloorDespawn() {
        cancelQuestTimers("end_7th_floor_attack");
        for (Monster monster : spawnedFollowers) {
            if ((monster != null) && !monster.isDead()) {
                monster.deleteMe();
            }
        }

        for (Monster monster : spawnedFollowerMinions) {
            if ((monster != null) && !monster.isDead()) {
                monster.deleteMe();
            }
        }

        spawnedFollowers.clear();
        spawnedFollowerMinions.clear();
        startQuestTimer("cube_68_spawn", 60000, null, null);
    }
}
