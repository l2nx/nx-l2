/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.script.Monsters;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * The monsters of one run that go where they are called. Whoever hits one draws it into a fight; after it the monster
 * goes on. No player has to be near.
 */
@SingleWriter
public final class Marches {
    /** Hate for something farther away than the next region is forgotten. */
    private static final int SEES_ITS_PREY = 600;

    private final List<March> marches = new ArrayList<>();

    @RequiredArgsConstructor
    private static final class March {
        private final Attackable walker;
        private final Location goal;
        private final Npc caller;
        private final Npc prey;
        private final String route;
        private boolean onItsWay;

        /** To feed somebody it walks, to attack it runs. */
        void hurry() {
            if (prey == null) {
                walker.setWalking();
            } else {
                walker.setRunning();
            }
        }
    }

    public void send(Npc walker, Location goal) {
        WorldPartition.assertOwner();
        send(new March(Monsters.needed(walker, walker.asAttackable()), goal, null, null, null));
    }

    /** @param route of {@code Routes.xml}, to a place from where the way to the prey is found in one search */
    public void send(Attackable walker, Npc prey, Npc caller, String route) {
        WorldPartition.assertOwner();
        send(new March(walker, prey.getLocation(), caller, prey, route));
    }

    private void send(March march) {
        march.walker.setSleepless(true);
        march.walker.setCanReturnToSpawnPoint(false);
        marches.add(march);
        goOn(march);
    }

    public boolean includes(Attackable walker) {
        WorldPartition.assertOwner();
        return marches.stream().anyMatch(march -> march.walker == walker);
    }

    /** At the end of the run. */
    public void clear() {
        WorldPartition.assertOwner();
        marches.forEach(march -> release(march.walker));
        marches.clear();
    }

    /** To be called once a second. */
    public void goOn() {
        WorldPartition.assertOwner();
        marches.removeIf(march -> {
            // Its spawn brings the same object back.
            final boolean over = march.walker.isDead() || !march.walker.isSpawned();
            if (over) {
                release(march.walker);
            }
            return over;
        });
        marches.forEach(Marches::goOn);
    }

    /** What this one has called goes home, unless it is in a fight with somebody. */
    public void callBack(Npc caller) {
        WorldPartition.assertOwner();
        marches.removeIf(march -> {
            if (march.caller != caller) {
                return false;
            }
            final Attackable walker = march.walker;
            release(walker);
            walker.stopHating(march.prey);
            if (!walker.isDead() && (walker.getMostHated() == null)) {
                walker.clearAggroList();
                // The way back may be too long for one search, and then it would lead through the walls.
                walker.teleToLocation(walker.getSpawn().getLocation());
            }
            return true;
        });
    }

    private static void release(Attackable walker) {
        WalkingManager.getInstance().cancelMoving(walker);
        walker.setSleepless(false);
        walker.setCanReturnToSpawnPoint(true);
    }

    private static void goOn(March march) {
        final Attackable walker = march.walker;
        final Creature enemy = walker.getMostHated();
        if ((enemy != null) && (enemy != march.prey)) {
            return;
        }

        if ((march.prey != null) && walker.isInsideRadius3D(march.prey, SEES_ITS_PREY)) {
            if (enemy == null) {
                walker.addDamageHate(march.prey, 0, 1);
            }
            if (walker.getAI().getIntention() != Intention.ATTACK) {
                walker.getAI().setIntentionAttack(march.prey);
            }
        } else if (!walker.isMoving()) {
            walk(march);
        }
    }

    private static void walk(March march) {
        final Attackable walker = march.walker;
        final WalkingManager routes = WalkingManager.getInstance();
        if ((march.route != null) && !march.onItsWay) {
            march.onItsWay = true;
            // A route begins from there only.
            walker.getAI().setIntentionActive();
            routes.startMoving(walker, march.route);
        } else if (routes.getRouteName(walker) != null) {
            routes.startMoving(walker, routes.getRouteName(walker));
        } else {
            march.hurry();
            walker.getAI().setIntentionMoveTo(march.goal);
        }
    }
}
