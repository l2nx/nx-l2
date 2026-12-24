/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;

/** Begins and ends the {@link Life} of an object of the world or of a reflection. World loop only. */
public final class Lives {
    private Lives() {}

    /** The life of an NPC that decayed, or of a player who is not in the world, is over. */
    static Life of(WorldObject object) {
        final Life life = Life.KEY.get(object);
        if (life != null) {
            return life;
        }

        // Most NPCs never need one, so it begins with the first use.
        if ((object instanceof Npc npc) && !npc.isDecayed()) {
            return begin(npc);
        }
        final Life over = new Life();
        over.end();
        return over;
    }

    public static Life begin(WorldObject object) {
        final Life life = new Life();
        Life.KEY.attach(object, life);
        return life;
    }

    /** For what is no object of the world. */
    public static Life begin() {
        return new Life();
    }

    /** @param ending must not throw; for one whose life is over already it never runs */
    public static void whenOver(WorldObject object, Runnable ending) {
        of(object).onEnd(ending);
    }

    /** @param ending the same object {@link #whenOver} got */
    public static void forget(WorldObject object, Runnable ending) {
        of(object).forget(ending);
    }

    /** A respawn is a new life, although the {@code Npc} is the same object. */
    public static void end(WorldObject object) {
        final Life life = Life.KEY.get(object);
        if (life != null) {
            Life.KEY.detach(object);
            life.end();
        }
    }

    public static void end(Life life) {
        life.end();
    }
}
