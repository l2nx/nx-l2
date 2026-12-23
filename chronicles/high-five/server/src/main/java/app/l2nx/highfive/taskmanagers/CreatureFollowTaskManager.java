/*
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
package app.l2nx.highfive.taskmanagers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.movement.Routes;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import java.util.concurrent.TimeUnit;

/**
 * @author Mobius
 */
@SingleWriter
public class CreatureFollowTaskManager {
    private final Object2IntLinkedOpenHashMap<Creature> normalFollowCreatures = new Object2IntLinkedOpenHashMap<>();
    private final Object2IntLinkedOpenHashMap<Creature> attackFollowCreatures = new Object2IntLinkedOpenHashMap<>();

    protected CreatureFollowTaskManager() {
        WorldPartition.loop().scheduleAtFixedRate(new CreatureFollowNormalTask(), 1000, 1000, TimeUnit.MILLISECONDS);
        WorldPartition.loop().scheduleAtFixedRate(new CreatureFollowAttackTask(), 500, 500, TimeUnit.MILLISECONDS);
    }

    @SingleWriter
    protected class CreatureFollowNormalTask implements Runnable {
        @Override
        public void run() {
            WorldPartition.assertOwner();
            followAll(normalFollowCreatures);
        }
    }

    @SingleWriter
    protected class CreatureFollowAttackTask implements Runnable {
        @Override
        public void run() {
            WorldPartition.assertOwner();
            followAll(attackFollowCreatures);
        }
    }

    // A follow may move AI and remove or add followers, so the walk is over a copy and skips the ones removed.
    private void followAll(Object2IntLinkedOpenHashMap<Creature> followers) {
        try (ScratchBuffers.Snapshot<Creature> creatures = ScratchBuffers.snapshot(followers.keySet())) {
            for (Creature creature : creatures) {
                if (followers.containsKey(creature)) {
                    follow(creature, followers.getInt(creature));
                }
            }
        }
    }

    protected void follow(Creature creature, int range) {
        try {
            if (creature.hasAI()) {
                final CreatureAI ai = creature.getAI();
                if (ai != null) {
                    final WorldObject followTarget = ai.getFollowTarget();
                    if (followTarget == null) {
                        if (creature.isSummon()) {
                            creature.asSummon().setFollowStatus(false);
                        }

                        ai.setIntentionIdle();
                        return;
                    }

                    final int followRange = range == -1 ? ClockBridge.random().nextInt(50, 101) : range;
                    if (!creature.isInsideRadius3D(followTarget, followRange)) {
                        if (!creature.isInsideRadius3D(followTarget, 3000)) {
                            // Too far, e.g. after a teleport.
                            if (creature.isSummon()) {
                                creature.asSummon().setFollowStatus(false);
                            }

                            ai.setIntentionIdle();
                            return;
                        }

                        ai.moveToPawn(followTarget, followRange);
                        if (Routes.isAwaited(creature)) {
                            return;
                        }
                        // GeoEngine can reject a route without raising ARRIVED; revalidate instead of waiting forever.
                        final boolean stuck = (creature.isAttackable() || creature.isSummon())
                                && !creature.isMoving()
                                && Routes.cannotGetNearer(creature, followTarget);
                        if (stuck) {
                            // The attack of a monster has a timeout of its own, anything else would wait for ever. A
                            // summon goes back to its owner.
                            if ((ai.getIntention() == Intention.CAST)
                                    || (creature.isSummon() && (ai.getIntention() == Intention.ATTACK))) {
                                ai.setIntentionActive();
                            }
                            return;
                        }

                        if (!creature.isMoving()
                                && ((ai.getIntention() == Intention.ATTACK) || (ai.getIntention() == Intention.CAST))) {
                            ai.notifyActionArrived();
                        }
                    } else if (!creature.isMoving()
                            && ((ai.getIntention() == Intention.ATTACK) || (ai.getIntention() == Intention.CAST))) {
                        // This task can observe arrival before the movement manager does.
                        Routes.stopAwaiting(creature);
                        ai.notifyActionArrived();
                    }
                } else {
                    remove(creature);
                }
            } else {
                remove(creature);
            }
        } catch (Exception e) {
        }
    }

    public boolean isFollowing(Creature creature) {
        WorldPartition.assertOwner();
        return normalFollowCreatures.containsKey(creature) || attackFollowCreatures.containsKey(creature);
    }

    public void addNormalFollow(Creature creature, int range) {
        WorldPartition.assertOwner();
        normalFollowCreatures.putIfAbsent(creature, range);
        follow(creature, range);
    }

    public void addAttackFollow(Creature creature, int range) {
        WorldPartition.assertOwner();
        attackFollowCreatures.putIfAbsent(creature, range);
        follow(creature, range);
    }

    public void remove(Creature creature) {
        WorldPartition.assertOwner();
        normalFollowCreatures.removeInt(creature);
        attackFollowCreatures.removeInt(creature);
    }

    public static CreatureFollowTaskManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final CreatureFollowTaskManager INSTANCE = new CreatureFollowTaskManager();
    }
}
