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
package app.l2nx.highfive.scripts.ai.areas.Hellbound;

import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.custom.HellboundStatusConfig;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.handler.AdminCommandHandler;
import app.l2nx.highfive.handler.VoicedCommandHandler;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.hellbound.HellboundLevelChanged;
import app.l2nx.highfive.hellbound.HellboundSpawns;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.partition.InTurns;
import app.l2nx.highfive.script.OldScriptEvents;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.scripts.handlers.chat.commands.admin.AdminHellbound;
import app.l2nx.highfive.scripts.handlers.chat.commands.voiced.HellboundStatus;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;

/**
 * Hellbound Engine.
 * @author Zoey76
 */
@Slf4j
public class HellboundEngine extends Script {
    private static final Hellbound HELLBOUND = new Hellbound();
    private static final Map<Integer, Integer> LEVEL_THAT_OPENS_A_DOOR =
            Map.of(19250001, 5, 19250002, 5, 20250001, 9, 20250002, 7);
    private static final int DEREK = 18465;

    private final InTurns turns = new InTurns();

    public HellboundEngine() {
        addKillId(HellboundPointData.getInstance().getPointsInfo().keySet());
        addHandler(AdminCommandHandler.getInstance(), new AdminHellbound());
        if (HellboundStatusConfig.HELLBOUND_STATUS) {
            addHandler(VoicedCommandHandler.getInstance(), new HellboundStatus());
        }
        OldScriptEvents.happened(this, HellboundLevelChanged.class, this::onLevel);
        // Once the scripts of all its inhabitants are there.
        startQuestTimer("SETTLE", 1000, null, null);

        log.info("Hellbound is at level {} with trust {}", HELLBOUND.level(), HELLBOUND.trust());
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        if (event.equals("SETTLE")) {
            settle();
        }
        return super.onEvent(event, npc, player);
    }

    private void onLevel(HellboundLevelChanged level) {
        settle();
        // The one who opens the island hears of it from his quest.
        if (level.before() > 0) {
            World.broadcastToAllOnlinePlayers(ServerLineShown.announcing(ScriptText.HELLBOUND_LEVEL_REACHED)
                    .number(level.now())
                    .build());
        }
    }

    private void settle() {
        moveInhabitants();
        moveDoors();
    }

    private void moveInhabitants() {
        final HellboundSpawns hellboundSpawns = HellboundSpawns.getInstance();
        final int level = HELLBOUND.level();
        final Map<Boolean, List<Spawn>> ofThisLevel = hellboundSpawns.getSpawns().stream()
                .collect(Collectors.partitioningBy(spawn -> level >= hellboundSpawns.getSpawnMinLevel(spawn)
                        && level <= hellboundSpawns.getSpawnMaxLevel(spawn)));

        turns.sendAwaySpawned(ofThisLevel.get(false), npc -> {
            // The boss whose death has raised the level leaves its body to the hunters.
            if (npc.isSpawned() && !npc.isDead()) {
                npc.deleteMe();
            }
        });
        turns.bring(ofThisLevel.get(true), HellboundEngine::bring);

        log.info(
                "Level {} has {} spawns, {} others do not belong to it.",
                level,
                ofThisLevel.get(true).size(),
                ofThisLevel.get(false).size());
    }

    private static void bring(Spawn spawn) {
        spawn.startRespawn();
        final Npc npc = spawn.getLastSpawn();
        if (npc == null) {
            if (!spawn.isRespawnScheduled()) {
                spawn.doSpawn();
            }
            return;
        }

        // The one whose death has raised the level leaves its body to the hunters and comes back by its spawn.
        if (npc.isDead()) {
            return;
        }

        if (npc.isDecayed()) {
            npc.setDecayed(false);
        }

        if (!npc.isSpawned()) {
            npc.spawnMe();
        }

        Health.fillHpMp(npc);
    }

    private static void moveDoors() {
        LEVEL_THAT_OPENS_A_DOOR.forEach((doorId, level) -> {
            final Door door = DoorData.getInstance().getDoor(doorId);
            if (HELLBOUND.level() < level) {
                Doors.close(door);
            } else {
                Doors.open(door);
            }
        });
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        final int npcId = npc.getId();
        final int level = HELLBOUND.level();
        final HellboundPointData points = HellboundPointData.getInstance();
        if ((level >= points.getMinHbLvl(npcId))
                && (level <= points.getMaxHbLvl(npcId))
                && ((points.getLowestTrustLimit(npcId) == 0)
                        || (HELLBOUND.trust() > points.getLowestTrustLimit(npcId)))) {
            HELLBOUND.addTrust(points.getPointsAmount(npcId));
        }

        if ((npcId == DEREK) && (HELLBOUND.level() == 4)) {
            HELLBOUND.setLevel(5);
        }
    }
}
