/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.List;

/**
 * The monsters of one run that go where they are called. Whoever hits one draws it into a fight; after it the monster
 * goes on. No player has to be near.
 */
@SingleWriter
public final class Marches {
    /** Hate for something farther away than the next region is forgotten. */
    private static final int SEES_ITS_PREY = 600;

    private final List<March> marches = new ArrayList<>();

    /**
     * @param caller {@code null} when nobody calls it back
     * @param prey what it attacks at the goal, {@code null} for nothing
     */
    private record March(Attackable walker, Location goal, Npc caller, Npc prey) {
        /** To feed somebody it walks, to attack it runs. */
        void hurry() {
            if (prey == null) {
                walker.setWalking();
            } else {
                walker.setRunning();
            }
        }
    }

    public void send(Attackable walker, Location goal) {
        send(walker, goal, null, null);
    }

    public void send(Attackable walker, Npc prey, Npc caller) {
        send(walker, prey.getLocation(), caller, prey);
    }

    private void send(Attackable walker, Location goal, Npc caller, Npc prey) {
        WorldPartition.assertOwner();
        walker.setSleepless(true);
        walker.setCanReturnToSpawnPoint(false);
        final March march = new March(walker, goal, caller, prey);
        marches.add(march);
        goOn(march);
    }

    public boolean includes(Attackable walker) {
        WorldPartition.assertOwner();
        return marches.stream().anyMatch(march -> march.walker() == walker);
    }

    /** At the end of the run. */
    public void clear() {
        WorldPartition.assertOwner();
        marches.clear();
    }

    /** To be called once a second. */
    public void goOn() {
        WorldPartition.assertOwner();
        marches.removeIf(march -> {
            // Its spawn brings the same object back.
            final boolean over = march.walker().isDead() || !march.walker().isSpawned();
            if (over) {
                release(march.walker());
            }
            return over;
        });
        marches.forEach(Marches::goOn);
    }

    /** What this one has called goes home, unless it is in a fight with somebody. */
    public void callBack(Npc caller) {
        WorldPartition.assertOwner();
        marches.removeIf(march -> {
            if (march.caller() != caller) {
                return false;
            }
            final Attackable walker = march.walker();
            release(walker);
            walker.stopHating(march.prey());
            if (!walker.isDead() && (walker.getMostHated() == null)) {
                walker.returnHome();
            }
            return true;
        });
    }

    private static void release(Attackable walker) {
        walker.setSleepless(false);
        walker.setCanReturnToSpawnPoint(true);
    }

    private static void goOn(March march) {
        final Attackable walker = march.walker();
        final Creature enemy = walker.getMostHated();
        if ((enemy != null) && (enemy != march.prey())) {
            return;
        }

        if ((march.prey() != null) && walker.isInsideRadius3D(march.prey(), SEES_ITS_PREY)) {
            if (enemy == null) {
                walker.addDamageHate(march.prey(), 0, 1);
            }
            if (walker.getAI().getIntention() != Intention.ATTACK) {
                walker.getAI().setIntentionAttack(march.prey());
            }
        } else if (!walker.isMoving()) {
            march.hurry();
            walker.getAI().setIntentionMoveTo(march.goal());
        }
    }
}
