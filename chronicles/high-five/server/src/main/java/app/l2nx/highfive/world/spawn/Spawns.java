/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.spawn;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.mechanics.script.Quest;
import org.springframework.stereotype.Component;

/** Brings NPCs into the world and takes them out; none of them comes back by itself. */
@Component
public class Spawns {
    public Npc spawn(int npcId, Location place) {
        return spawn(npcId, place, 0);
    }

    /** @param reflection 0 for the open world */
    public Npc spawn(int npcId, Location place, int reflection) {
        return spawned(Quest.addSpawn(npcId, place, false, 0, false, reflection), npcId, place);
    }

    /** Some steps away from the place, so that several do not stand in one another. */
    public Npc spawnNear(int npcId, Location place) {
        return spawned(Quest.addSpawn(npcId, place, true, 0, false, place.getInstanceId()), npcId, place);
    }

    /** As {@link #spawnNear}, with the animation of a summoning. */
    public Npc summonNear(int npcId, Location place) {
        return spawned(Quest.addSpawn(npcId, place, true, 0, true, place.getInstanceId()), npcId, place);
    }

    private static Npc spawned(Npc npc, int npcId, Location place) {
        if (npc == null) {
            throw new IllegalStateException("The NPC " + npcId + " cannot appear at " + place);
        }
        return npc;
    }

    /** Does nothing for an NPC that is gone already. */
    public void despawn(Npc npc) {
        if (!npc.isDecayed()) {
            npc.deleteMe();
        }
    }
}
