/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.movement;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.managers.WalkingManager;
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

    /** @param route the name of a route of the datapack; hears of its end who asked for {@code routeFinished} */
    public void walkRoute(Npc npc, String route) {
        WalkingManager.getInstance().startMoving(npc, route);
    }

    /** Ends a {@link #follow}. */
    public void stay(Npc npc) {
        npc.setTarget(null);
        npc.getAI().stopFollow();
        npc.getAI().setIntentionIdle();
    }

    public void walk(Npc npc) {
        npc.setWalking();
    }
}
