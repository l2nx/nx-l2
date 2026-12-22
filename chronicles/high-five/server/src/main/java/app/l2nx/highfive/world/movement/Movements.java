/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.movement;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import org.springframework.stereotype.Component;

@Component
public class Movements {
    /** Within the reflection, or the open world, the creature is in. */
    public void teleport(Creature creature, Location place) {
        creature.teleToLocation(place, creature.getInstanceId(), 0);
    }

    public void teleport(Creature creature, Location place, int reflection) {
        creature.teleToLocation(place, reflection, 0);
    }

    public void moveTo(Npc npc, Location place) {
        npc.getAI().setIntentionMoveTo(place);
    }

    public void follow(Npc npc, Creature leader) {
        npc.setTarget(leader);
        npc.getAI().setIntentionFollow(leader);
    }

    public void walk(Npc npc) {
        npc.setWalking();
    }
}
