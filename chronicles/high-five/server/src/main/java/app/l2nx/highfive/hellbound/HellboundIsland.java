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
package app.l2nx.highfive.hellbound;

import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.hellbound.HellboundSpawns.Inhabitant;
import app.l2nx.highfive.partition.InTurns;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Its inhabitants and its doors, which follow the level: with each new one some leave and others come, a few in each pass.
 *
 * @author Zoey76
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HellboundIsland {
    private static final Map<Integer, Integer> LEVEL_THAT_OPENS_A_DOOR =
            Map.of(19250001, 5, 19250002, 5, 20250001, 9, 20250002, 7);

    private final Hellbound hellbound;
    private final InTurns turns = new InTurns();

    private List<Inhabitant> inhabitants = List.of();

    /** At the start of the server, once the scripts of all the inhabitants are there. */
    public void load() {
        WorldPartition.assertOwner();
        inhabitants = new HellboundSpawns().read();
        follow(hellbound.level());
    }

    @EventListener
    void onLevel(HellboundLevelChanged level) {
        follow(level.now());
    }

    private void follow(int level) {
        moveInhabitants(level);
        moveDoors(level);
    }

    private void moveInhabitants(int level) {
        final Map<Boolean, List<Spawn>> ofThisLevel = inhabitants.stream()
                .collect(Collectors.partitioningBy(
                        one -> one.livesAt(level), Collectors.mapping(Inhabitant::spawn, Collectors.toList())));

        turns.sendAwaySpawned(ofThisLevel.get(false), npc -> {
            // The boss whose death has raised the level leaves its body to the hunters.
            if (npc.isSpawned() && !npc.isDead()) {
                npc.deleteMe();
            }
        });
        turns.bring(ofThisLevel.get(true), HellboundIsland::bring);

        log.info(
                "Hellbound is at level {} with trust {}: {} spawns, {} others do not belong to it.",
                level,
                hellbound.trust(),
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

        // Who lives here at the new level too is left alone. The one whose death has raised the level leaves its body to the
        // hunters and comes back by its spawn.
        if (npc.isDead() || npc.isSpawned()) {
            return;
        }

        if (npc.isDecayed()) {
            npc.setDecayed(false);
        }

        npc.spawnMe();
        Health.fillHpMp(npc);
    }

    private static void moveDoors(int level) {
        LEVEL_THAT_OPENS_A_DOOR.forEach((doorId, opensAt) -> {
            final Door door = DoorData.getInstance().getDoor(doorId);
            if (level < opensAt) {
                Doors.close(door);
            } else {
                Doors.open(door);
            }
        });
    }
}
