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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Zones.TowerOfNaia;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.npc.MinionList;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.LocationUtil;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

/**
 * Tower Of Naia.
 * @author GKR
 */
public class TowerOfNaia extends Script {
    private static final int LOCK = 18491;
    private static final int CONTROLLER = 18492;
    private static final int ROOM_MANAGER_FIRST = 18494;
    private static final int ROOM_MANAGER_LAST = 18505;
    private static final int DWARVEN_GHOST = 32370;
    private static final int[] TOWER_MONSTERS = {
        18490, 22393, 22394, 22395, 22411, 22412, 22413, 22439, 22440, 22441, 22442
    };

    private static Map<Integer, int[]> DOORS = new HashMap<>();
    private static Map<Integer, Integer> ZONES = new HashMap<>();
    private static Map<Integer, int[][]> SPAWNS = new HashMap<>();

    private Monster lock;
    private Npc controller;
    private int counter;

    private final Map<Integer, Boolean> activeRooms = new HashMap<>();
    private final Map<Integer, Collection<Npc>> spawns = new HashMap<>();

    static {
        // Format: entrance_door, exit_door
        DOORS.put(18494, new int[] {18250001, 18250002});
        DOORS.put(18495, new int[] {18250003, 18250004});
        DOORS.put(18496, new int[] {18250005, 18250006});
        DOORS.put(18497, new int[] {18250007, 18250008});
        DOORS.put(18498, new int[] {18250009, 18250010});
        DOORS.put(18499, new int[] {18250011, 18250101});
        DOORS.put(18500, new int[] {18250013, 18250014});
        DOORS.put(18501, new int[] {18250015, 18250102});
        DOORS.put(18502, new int[] {18250017, 18250018});
        DOORS.put(18503, new int[] {18250019, 18250103});
        DOORS.put(18504, new int[] {18250021, 18250022});
        DOORS.put(18505, new int[] {18250023, 18250024});

        ZONES.put(18494, 200020);
        ZONES.put(18495, 200021);
        ZONES.put(18496, 200022);
        ZONES.put(18497, 200023);
        ZONES.put(18498, 200024);
        ZONES.put(18499, 200025);
        ZONES.put(18500, 200026);
        ZONES.put(18501, 200027);
        ZONES.put(18502, 200028);
        ZONES.put(18503, 200029);
        ZONES.put(18504, 200030);
        ZONES.put(18505, 200031);
        // @formatter:off
        SPAWNS.put(18494, new int[][] {
            {22393, -46371, 246400, -9120, 0},
            {22394, -46435, 245830, -9120, 0},
            {22394, -46536, 246275, -9120, 0},
            {22393, -46239, 245996, -9120, 0},
            {22394, -46229, 246347, -9120, 0},
            {22394, -46019, 246198, -9120, 0},
        });
        SPAWNS.put(18495, new int[][] {
            {22439, -48146, 249597, -9124, -16280},
            {22439, -48144, 248711, -9124, 16368},
            {22439, -48704, 249597, -9104, -16380},
            {22439, -49219, 249596, -9104, -16400},
            {22439, -49715, 249601, -9104, -16360},
            {22439, -49714, 248696, -9104, 15932},
            {22439, -49225, 248710, -9104, 16512},
            {22439, -48705, 248708, -9104, 16576},
        });
        SPAWNS.put(18496, new int[][] {
            {22441, -51176, 246055, -9984, 0},
            {22441, -51699, 246190, -9984, 0},
            {22442, -52060, 245956, -9984, 0},
            {22442, -51565, 246433, -9984, 0},
        });
        SPAWNS.put(18497, new int[][] {
            {22440, -49754, 243866, -9968, -16328},
            {22440, -49754, 242940, -9968, 16336},
            {22440, -48733, 243858, -9968, -16208},
            {22440, -48745, 242936, -9968, 16320},
            {22440, -49264, 242946, -9968, 16312},
            {22440, -49268, 243869, -9968, -16448},
            {22440, -48186, 242934, -9968, 16576},
            {22440, -48185, 243855, -9968, -16448},
        });
        SPAWNS.put(18498, new int[][] {
            {22411, -46355, 246375, -9984, 0},
            {22411, -46167, 246160, -9984, 0},
            {22393, -45952, 245748, -9984, 0},
            {22394, -46428, 246254, -9984, 0},
            {22393, -46490, 245871, -9984, 0},
            {22394, -45877, 246309, -9984, 0},
        });
        SPAWNS.put(18499, new int[][] {
            {22395, -48730, 248067, -9984, 0},
            {22395, -49112, 248250, -9984, 0},
        });
        SPAWNS.put(18500, new int[][] {
            {22393, -51954, 246475, -10848, 0},
            {22394, -51421, 246512, -10848, 0},
            {22394, -51404, 245951, -10848, 0},
            {22393, -51913, 246206, -10848, 0},
            {22394, -51663, 245979, -10848, 0},
            {22394, -51969, 245809, -10848, 0},
            {22412, -51259, 246357, -10848, 0},
        });
        SPAWNS.put(18501, new int[][] {
            {22395, -48856, 243949, -10848, 0},
            {22395, -49144, 244190, -10848, 0},
        });
        SPAWNS.put(18502, new int[][] {
            {22441, -46471, 246135, -11704, 0},
            {22441, -46449, 245997, -11704, 0},
            {22441, -46235, 246187, -11704, 0},
            {22441, -46513, 246326, -11704, 0},
            {22441, -45889, 246313, -11704, 0},
        });
        SPAWNS.put(18503, new int[][] {
            {22395, -49067, 248050, -11712, 0},
            {22395, -48957, 248223, -11712, 0},
        });
        SPAWNS.put(18504, new int[][] {
            {22413, -51748, 246138, -12568, 0},
            {22413, -51279, 246200, -12568, 0},
            {22413, -51787, 246594, -12568, 0},
            {22413, -51892, 246544, -12568, 0},
            {22413, -51500, 245781, -12568, 0},
            {22413, -51941, 246045, -12568, 0},
        });
        SPAWNS.put(18505, new int[][] {
            {18490, -48238, 243347, -13376, 0},
            {18490, -48462, 244022, -13376, 0},
            {18490, -48050, 244045, -13376, 0},
            {18490, -48229, 243823, -13376, 0},
            {18490, -47871, 243208, -13376, 0},
            {18490, -48255, 243528, -13376, 0},
            {18490, -48461, 243780, -13376, 0},
            {18490, -47983, 243197, -13376, 0},
            {18490, -47841, 243819, -13376, 0},
            {18490, -48646, 243764, -13376, 0},
            {18490, -47806, 243850, -13376, 0},
            {18490, -48456, 243447, -13376, 0},
        });
        // @formatter:on
    }

    public TowerOfNaia() {
        addFirstTalkId(CONTROLLER);
        addStartNpc(CONTROLLER, DWARVEN_GHOST);
        addTalkId(CONTROLLER, DWARVEN_GHOST);
        addAttackId(LOCK);
        addKillId(LOCK);

        for (int npcId = ROOM_MANAGER_FIRST; npcId <= ROOM_MANAGER_LAST; npcId++) {
            addFirstTalkId(npcId);
            addTalkId(npcId);
            addStartNpc(npcId);
        }

        for (int npcId : TOWER_MONSTERS) {
            addKillId(npcId);
        }
    }

    @Override
    public void onActivate() {
        for (int npcId = ROOM_MANAGER_FIRST; npcId <= ROOM_MANAGER_LAST; npcId++) {
            initRoom(npcId);
        }

        lock = addSpawn(LOCK, 16409, 244438, 11620, -1048, false, 0, false).asMonster();
        controller = addSpawn(CONTROLLER, 16608, 244420, 11620, 31264, false, 0, false);
        counter = 90;
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        final int npcId = npc.getId();
        if (npcId == CONTROLLER) {
            if (lock == null) {
                return "18492-02.htm";
            }

            return "18492-01.htm";
        } else if ((npcId >= ROOM_MANAGER_FIRST)
                && (npcId <= ROOM_MANAGER_LAST)
                && activeRooms.containsKey(npcId)
                && !activeRooms.get(npcId)) {
            if (player.getParty() == null) {
                player.tell(MessageKey.YOU_MUST_BE_IN_A_PARTY_IN_ORDER_TO_OPERATE_THE_MACHINE);
                return null;
            }

            return "manager.htm";
        }

        return super.onFirstTalk(npc, player);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        String htmltext = event;

        // Timer. Spawns Naia Lock
        if (event.equalsIgnoreCase("spawn_lock")) {
            htmltext = null;
            lock = addSpawn(LOCK, 16409, 244438, 11620, -1048, false, 0, false).asMonster();
            counter = 90;
        }

        if (npc == null) {
            return null;
        }

        final int npcId = npc.getId();
        if (event.equalsIgnoreCase("18492-05.htm")) {
            if ((lock == null) || (lock.getCurrentHp() > (lock.getMaxHp() / 10))) {
                htmltext = null;
                npc.setTarget(player);
                npc.doCast(SkillData.getInstance().getSkill(5527, 1));
            }
        } else if (event.equalsIgnoreCase("teleport") && (lock != null)) {
            htmltext = null;
            if (lock.getCurrentHp() > (lock.getMaxHp() / 10)) {
                return null;
            }

            final Party party = player.getParty();
            if (party != null) {
                if (LocationUtil.checkIfInRange(3000, party.getLeader(), npc, true)) {
                    try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                        party.collectMembers(members);
                        for (Player partyMember : members) {
                            if (LocationUtil.checkIfInRange(2000, partyMember, npc, true)) {
                                partyMember.teleToLocation(-47271, 246098, -9120, true);
                            }
                        }
                    }

                    lock.deleteMe();
                    lock = null;
                    cancelQuestTimers("spawn_lock");
                    startQuestTimer("spawn_lock", 1200000, null, null);
                } else {
                    npc.setTarget(player);
                    npc.doCast(SkillData.getInstance().getSkill(5527, 1));
                }
            } else {
                player.teleToLocation(-47271, 246098, -9120);
                lock.deleteMe();
                lock = null;
                cancelQuestTimers("spawn_lock");
                startQuestTimer("spawn_lock", 1200000, null, null);
            }
        } else if (event.equalsIgnoreCase("go") && activeRooms.containsKey(npcId) && !activeRooms.get(npcId)) {
            htmltext = null;
            final Party party = player.getParty();
            if (party != null) {
                clearRoom(npcId, inside -> inside.getParty() != party);
                startRoom(npcId);
                WorldPartition.loop().schedule(new StopRoomTask(npcId), 300000, TimeUnit.MILLISECONDS);
            } else {
                player.tell(MessageKey.YOU_MUST_BE_IN_A_PARTY_IN_ORDER_TO_OPERATE_THE_MACHINE);
            }
        }

        return htmltext;
    }

    @Override
    public void onAttack(Npc npc, Player attacker, int damage, boolean isSummon, Skill skill) {
        if ((lock != null) && (npc.getObjectId() == lock.getObjectId())) {
            final int remaindedHpPercent = (int) ((npc.getCurrentHp() * 100) / npc.getMaxHp());
            if ((remaindedHpPercent <= counter) && (controller != null)) {
                if (counter == 50) {
                    MinionList.spawnMinion(lock, 18493);
                } else if (counter == 10) {
                    MinionList.spawnMinion(lock, 18493);
                    MinionList.spawnMinion(lock, 18493);
                }

                controller.say(
                        ChatType.NPC_GENERAL, NpcStringId.EMERGENCY_EMERGENCY_THE_OUTER_WALL_IS_WEAKENING_RAPIDLY);
                counter -= 10;
            }
        }
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        final int npcId = npc.getId();
        if (npcId == LOCK) {
            lock = null;
            cancelQuestTimers("spawn_lock");
            startQuestTimer("spawn_lock", 300000, null, null);
        } else if (Arrays.binarySearch(TOWER_MONSTERS, npcId) >= 0) {
            int managerId = 0;
            for (ZoneType zone : ZoneManager.getInstance().getZones(npc.getX(), npc.getY(), npc.getZ())) {
                if (ZONES.containsValue(zone.getId())) {
                    for (Entry<Integer, Integer> entry : ZONES.entrySet()) {
                        if (entry.getValue() == zone.getId()) {
                            managerId = entry.getKey();
                            break;
                        }
                    }
                }
            }

            if ((managerId > 0) && spawns.containsKey(managerId)) {
                final Collection<Npc> spawned = spawns.get(managerId);
                spawned.remove(npc);
                if (spawned.isEmpty() && DOORS.containsKey(managerId)) {
                    final int[] doorList = DOORS.get(managerId);
                    Doors.open(DoorData.getInstance().getDoor(doorList[1]));
                    spawns.remove(managerId);
                }
            }
        }
    }

    protected void initRoom(int managerId) {
        clearRoom(managerId, _ -> true);
        activeRooms.put(managerId, false);

        final int[] doorListA = DOORS.get(managerId);
        if (doorListA != null) {
            Doors.open(DoorData.getInstance().getDoor(doorListA[0]));
            Doors.close(DoorData.getInstance().getDoor(doorListA[1]));
        }

        if (spawns.containsKey(managerId) && (spawns.get(managerId) != null)) {
            for (Npc npc : spawns.get(managerId)) {
                if ((npc != null) && !npc.isDead()) {
                    npc.deleteMe();
                }
            }

            spawns.get(managerId).clear();
            spawns.remove(managerId);
        }
    }

    private void startRoom(int managerId) {
        activeRooms.put(managerId, true);

        final int[] doorListB = DOORS.get(managerId);
        if (doorListB != null) {
            Doors.close(DoorData.getInstance().getDoor(doorListB[0]));
        }

        final int[][] spawnList = SPAWNS.get(managerId);
        if (spawnList != null) {
            final Collection<Npc> spawned = new LinkedHashSet<>();
            for (int[] spawn : spawnList) {
                final Npc spawnedNpc = addSpawn(spawn[0], spawn[1], spawn[2], spawn[3], spawn[4], false, 0, false);
                spawned.add(spawnedNpc);
            }

            if (!spawned.isEmpty()) {
                spawns.put(managerId, spawned);
            }
        }
    }

    private static void clearRoom(int managerId, Predicate<Player> hasToGo) {
        final ZoneType room = ZoneManager.getInstance().getZoneById(ZONES.get(managerId));
        Parting.sendAway(
                room.getPlayersInside().stream().filter(hasToGo).toList(),
                room::isCharacterInZone,
                player -> player.teleToLocation(16110, 243841, 11616));
    }

    private class StopRoomTask implements Runnable {
        private final int managerId;

        public StopRoomTask(int managerId) {
            this.managerId = managerId;
        }

        @Override
        public void run() {
            initRoom(managerId);
        }
    }
}
