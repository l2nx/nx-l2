/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.geo.Geo;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

/** Who is around an NPC, for scripts whose NPCs act together or on everybody near. Whom a script has called itself it remembers instead. */
@Component
public class Neighbours {
    /** Whether nothing stands between, a wall or a closed door. */
    public boolean canSee(Npc npc, Creature other) {
        return Geo.canSee(npc, other);
    }

    /** The living ones of these kinds, in the same reflection, without the NPC itself. */
    public List<Npc> of(Npc npc, int radius, int... npcIds) {
        return World.getVisibleObjectsInRange(npc, Npc.class, radius).stream()
                .filter(other -> (other != npc)
                        && !other.isDead()
                        && (other.getInstanceId() == npc.getInstanceId())
                        && IntStream.of(npcIds).anyMatch(id -> id == other.getId()))
                .toList();
    }

    /** Those of {@link #of} that no wall hides from the NPC. */
    public List<Npc> inSightOf(Npc npc, int radius, int... npcIds) {
        return of(npc, radius, npcIds).stream()
                .filter(other -> Geo.canSee(npc, other))
                .toList();
    }

    /**
     * Everybody of the kind in the same reflection, also the dead, without the NPC itself. The action may change who is there: one who
     * is gone or out of the radius when their turn comes is passed over.
     */
    public <T extends Creature> void forEach(Npc npc, int radius, Class<T> kind, Consumer<T> action) {
        World.forEachVisibleObjectInRange(npc, kind, radius, action);
    }

    /** @return the nearest of the kind the NPC has in view that fits; {@code null} for none */
    public <T extends Creature> T nearest(Npc npc, Class<T> kind, Predicate<T> which) {
        return World.getNearestVisibleObject(npc, kind, which);
    }

    /** @return some player in view with whom the NPC may begin a fight, however many there are; {@code null} for none */
    public Player anyPlayer(Npc npc, int radius) {
        return World.getFirstVisibleObjectInRange(npc, Player.class, radius, player -> !npc.isLeavingAlone(player));
    }
}
