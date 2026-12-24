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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Zones.AnomicFoundry;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.skill.Skill;
import java.util.HashMap;
import java.util.Map;

/**
 * Anomic Foundry.
 * @author GKR
 */
public class AnomicFoundry extends Script {
    private static final Hellbound HELLBOUND = new Hellbound();

    // NPCs
    private static int LABORER = 22396;
    private static int FOREMAN = 22397;
    private static int LESSER_EVIL = 22398;
    private static int GREATER_EVIL = 22399;

    // Misc
    private final Map<Integer, Integer> atkIndex = new HashMap<>();

    // npcId, x, y, z, heading, max count
    // @formatter:off
    private static int[][] SPAWNS = {
        {LESSER_EVIL, 27883, 248613, -3209, -13248, 5},
        {LESSER_EVIL, 26142, 246442, -3216, 7064, 5},
        {LESSER_EVIL, 27335, 246217, -3668, -7992, 5},
        {LESSER_EVIL, 28486, 245913, -3698, 0, 10},
        {GREATER_EVIL, 28684, 244118, -3700, -22560, 10},
    };
    // @formatter:on

    private int respawnTime = 60000;
    private static final int respawnMin = 20000;
    private static final int respawnMax = 300000;

    private final int[] spawned = {0, 0, 0, 0, 0};

    public AnomicFoundry() {
        addAggroRangeEnterId(LABORER);
        addAttackId(LABORER);
        addKillId(LABORER, LESSER_EVIL, GREATER_EVIL);
        addSpawnId(LABORER, LESSER_EVIL, GREATER_EVIL);
        addTeleportId(LABORER, LESSER_EVIL, GREATER_EVIL);
        startQuestTimer("make_spawn_1", respawnTime, null, null);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        if (event.equalsIgnoreCase("make_spawn_1")) {
            if (HELLBOUND.level() >= 10) {
                final int idx = getRandom(3);
                if (spawned[idx] < SPAWNS[idx][5]) {
                    addSpawn(
                            SPAWNS[idx][0],
                            SPAWNS[idx][1],
                            SPAWNS[idx][2],
                            SPAWNS[idx][3],
                            SPAWNS[idx][4],
                            false,
                            0,
                            false);
                    respawnTime += 10000;
                }
            }
            // Also below that level: Hellbound may still grow.
            startQuestTimer("make_spawn_1", respawnTime, null, null);
        } else if (event.equalsIgnoreCase("make_spawn_2")) {
            if (spawned[4] < SPAWNS[4][5]) {
                addSpawn(SPAWNS[4][0], SPAWNS[4][1], SPAWNS[4][2], SPAWNS[4][3], SPAWNS[4][4], false, 0, false);
            }
        } else if (event.equalsIgnoreCase("return_laborer")) {
            if ((npc != null) && !npc.isDead()) {
                npc.asAttackable().returnHome();
            }
        } else if (event.equalsIgnoreCase("reset_respawn_time")) {
            respawnTime = 60000;
        }

        return super.onEvent(event, npc, player);
    }

    @Override
    public void onAggroRangeEnter(Npc npc, Player player, boolean isSummon) {
        if (getRandom(10000) < 2000) {
            requestHelp(npc, player, 500, FOREMAN);
            requestHelp(npc, player, 500, LESSER_EVIL);
            requestHelp(npc, player, 500, GREATER_EVIL);
        }
    }

    @Override
    public void onAttack(Npc npc, Player attacker, int damage, boolean isSummon, Skill skill) {
        int atkIndex = this.atkIndex.containsKey(npc.getObjectId()) ? this.atkIndex.get(npc.getObjectId()) : 0;
        if (atkIndex == 0) {
            npc.say(ChatType.NPC_GENERAL, NpcStringId.ENEMY_INVASION_HURRY_UP);
            cancelQuestTimer("return_laborer", npc, null);
            startQuestTimer("return_laborer", 60000, npc, null);
            if (respawnTime > respawnMin) {
                respawnTime -= 5000;
            } else if ((respawnTime <= respawnMin) && (getQuestTimer("reset_respawn_time", null, null) == null)) {
                startQuestTimer("reset_respawn_time", 600000, null, null);
            }
        }

        if (!npc.isDead() && (getRandom(10000) < 2000)) {
            atkIndex++;
            this.atkIndex.put(npc.getObjectId(), atkIndex);
            requestHelp(npc, attacker, 1000 * atkIndex, FOREMAN);
            requestHelp(npc, attacker, 1000 * atkIndex, LESSER_EVIL);
            requestHelp(npc, attacker, 1000 * atkIndex, GREATER_EVIL);
            if (getRandom(10) < 1) {
                npc.getAI()
                        .setIntentionMoveTo(new Location(
                                (npc.getX() + getRandom(-800, 800)),
                                (npc.getY() + getRandom(-800, 800)),
                                npc.getZ(),
                                npc.getHeading()));
            }
        }
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        if (getSpawnGroup(npc) >= 0) {
            spawned[getSpawnGroup(npc)]--;
            SpawnTable.getInstance().removeSpawn(npc.getSpawn());
        } else if (npc.getId() == LABORER) {
            if (getRandom(10000) < 8000) {
                npc.say(ChatType.NPC_GENERAL, NpcStringId.PROCESS_SHOULDN_T_BE_DELAYED_BECAUSE_OF_ME);
                if (respawnTime < respawnMax) {
                    respawnTime += 10000;
                } else if ((respawnTime >= respawnMax) && (getQuestTimer("reset_respawn_time", null, null) == null)) {
                    startQuestTimer("reset_respawn_time", 600000, null, null);
                }
            }

            atkIndex.remove(npc.getObjectId());
        }
    }

    @Override
    public void onSpawn(Npc npc) {
        SpawnTable.getInstance().addSpawn(npc.getSpawn());
        if (getSpawnGroup(npc) >= 0) {
            spawned[getSpawnGroup(npc)]++;
        }

        if (npc.getId() == LABORER) {
            npc.setRandomWalking(false);
        }
    }

    @Override
    protected void onTeleport(Npc npc) {
        if ((getSpawnGroup(npc) >= 0) && (getSpawnGroup(npc) <= 2)) {
            spawned[getSpawnGroup(npc)]--;
            SpawnTable.getInstance().removeSpawn(npc.getSpawn());
            npc.scheduleDespawn(100);
            if (spawned[3] < SPAWNS[3][5]) {
                addSpawn(SPAWNS[3][0], SPAWNS[3][1], SPAWNS[3][2], SPAWNS[3][3], SPAWNS[3][4], false, 0, false);
            }
        } else if (getSpawnGroup(npc) == 3) {
            startQuestTimer("make_spawn_2", respawnTime * 2, null, null);
            spawned[3]--;
            SpawnTable.getInstance().removeSpawn(npc.getSpawn());
            npc.scheduleDespawn(100);
        }
    }

    private static int getSpawnGroup(Npc npc) {
        final int coordX = npc.getSpawn().getX();
        final int coordY = npc.getSpawn().getY();
        final int npcId = npc.getId();
        for (int i = 0; i < 5; i++) {
            if ((SPAWNS[i][0] == npcId) && (SPAWNS[i][1] == coordX) && (SPAWNS[i][2] == coordY)) {
                return i;
            }
        }

        return -1;
    }

    // Zoey76: TODO: This should be done with onFactionCall(..)
    private void requestHelp(Npc requester, Player agressor, int range, int helperId) {
        for (Spawn spawn : SpawnTable.getInstance().getSpawns(helperId)) {
            final Monster monster = spawn.getLastSpawn().asMonster();
            if ((monster != null)
                    && (agressor != null)
                    && !monster.isDead()
                    && monster.isInsideRadius3D(requester, range)
                    && !agressor.isDead()) {
                monster.addDamageHate(agressor, 0, 1000);
            }
        }
    }
}
