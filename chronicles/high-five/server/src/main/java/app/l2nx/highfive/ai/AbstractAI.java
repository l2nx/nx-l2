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
package app.l2nx.highfive.ai;

import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.clock.GameTime;
import app.l2nx.highfive.combat.RestartPoints;
import app.l2nx.highfive.combat.view.AttackStanceChanged;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.geo.ClosedDoor;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.movement.Routes;
import app.l2nx.highfive.movement.view.MovementStarted;
import app.l2nx.highfive.movement.view.MovementStopped;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.taskmanagers.CreatureFollowTaskManager;
import java.util.Collection;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

public abstract class AbstractAI {
    @Getter
    protected final Creature actor;

    @Getter
    protected Intention intention = Intention.IDLE;

    @Getter
    protected boolean autoAttacking;

    @Getter
    protected int clientMovingToPawnOffset;

    @Getter
    @Setter(AccessLevel.PROTECTED)
    private WorldObject target;

    @Getter
    @Setter(AccessLevel.PROTECTED)
    private WorldObject castTarget;

    @Getter
    @Setter(AccessLevel.PROTECTED)
    protected Damageable attackTarget;

    @Getter
    protected WorldObject followTarget;

    protected Skill skill;

    private int moveToPawnTimeout;

    @Getter
    @Setter
    private NextAction nextAction;

    protected AbstractAI(Creature creature) {
        actor = creature;
    }

    /** Intention to replay after a CAST finishes; {@code null} if none. */
    public Intention getNextIntention() {
        return null;
    }

    public abstract void setIntentionIdle();

    public abstract void setIntentionActive();

    public abstract void setIntentionRest();

    public abstract void setIntentionAttack(WorldObject target);

    public abstract void setIntentionCast(Skill skill, WorldObject target);

    public abstract void setIntentionMoveTo(ILocational destination);

    public abstract void setIntentionFollow(WorldObject target);

    public abstract void setIntentionPickUp(WorldObject item);

    public abstract void setIntentionInteract(WorldObject object);

    public abstract void notifyActionThink();

    public abstract void notifyActionAttacked(WorldObject attacker);

    public abstract void notifyActionAggression(WorldObject target, int aggro);

    public abstract void notifyActionStunned();

    public abstract void notifyActionParalyzed();

    public abstract void notifyActionSleeping();

    public abstract void notifyActionRooted();

    public abstract void notifyActionConfused();

    public abstract void notifyActionMuted();

    public abstract void notifyActionEvaded(WorldObject attacker);

    public abstract void notifyActionReadyToAct();

    public abstract void notifyActionUserCmd(Object arg0, Object arg1);

    public abstract void notifyActionArrived();

    public abstract void notifyActionArrivedRevalidate();

    public abstract void notifyActionArrivedBlocked(Location location);

    public abstract void notifyActionForgetObject(WorldObject object);

    public abstract void notifyActionCancel();

    public abstract void notifyActionDeath();

    public abstract void notifyActionFakeDeath();

    public abstract void notifyActionAfraid(WorldObject effector, boolean start);

    public abstract void notifyActionFinishCasting();

    protected void clientActionFailed() {
        if (actor.isPlayer()) {
            actor.tell(ActionCancelled.INSTANCE);
        }
    }

    public void moveToPawn(WorldObject pawn, int offsetValue) {
        if (!actor.isMovementDisabled() && !actor.isAttackingNow() && !actor.isCastingNow()) {
            int offset = offsetValue;
            if (offset < 10) {
                offset = 10;
            }

            // Throttles repeated calls, or the client gets the same movement too often.
            final int gameTime = GameTime.ticks();
            if (actor.isMoving() && (target == pawn)) {
                if (clientMovingToPawnOffset == offset) {
                    if (gameTime < moveToPawnTimeout) {
                        return;
                    }
                }
                // Minimum time to calculate new route is 2 seconds.
                else if (actor.isOnGeodataPath() && (gameTime < (moveToPawnTimeout + 10))) {
                    return;
                }
            }

            clientMovingToPawnOffset = offset;
            target = pawn;
            moveToPawnTimeout = gameTime;
            moveToPawnTimeout += 1000 / GameTime.MILLIS_IN_TICK;

            if (pawn == null) {
                return;
            }

            if (pawn instanceof Door door) {
                final GeoPoint here = new GeoPoint(actor.getX(), actor.getY(), actor.getZ());
                final GeoPoint place = ClosedDoor.placeBefore(
                        door, here, offset + actor.getTemplate().getCollisionRadius() + door.bodyRadius());
                // Another door may stand between, and not on the straight way to this one.
                if ((place != null) && isOpenWay(here, place)) {
                    if (walk(pawn, place.x(), place.y(), place.z(), 0)) {
                        actor.broadcastMoveToLocation();
                    }
                    return;
                }
            }

            if (!walk(pawn, pawn.getX(), pawn.getY(), pawn.getZ(), offset)) {
                return;
            }
            if ((actor.isAttackable() || actor.isSummon()) && !actor.isMoving()) {
                clientMovingToPawnOffset = 0;
                return;
            }

            if (pawn instanceof Damageable) {
                // Sent toward the pawn, the client would go all the way to the pawn, also where the path ends before
                // it.
                if (actor.isOnGeodataPath() || Routes.endsShort(actor)) {
                    clientMovingToPawnOffset = 0;
                    actor.broadcastMoveToLocation();
                } else {
                    final WorldRegion region = actor.getWorldRegion();
                    if ((region != null) && region.isActive()) {
                        Replication.emitMovement(actor, MovementStarted.toward(actor, pawn, offset));
                    }
                }
            } else {
                actor.broadcastMoveToLocation();
            }
        } else {
            clientActionFailed();
        }
    }

    /** Only a player attacks without a search for a way; anybody else would stand before what bars the straight one. */
    private boolean isOpenWay(GeoPoint here, GeoPoint place) {
        return actor.isPlayer()
                ? !Geo.obstructed(here, place, actor.getInstanceId())
                : Geo.canMove(actor, place.x(), place.y(), place.z());
    }

    public void moveTo(ILocational loc) {
        moveTo(loc.getX(), loc.getY(), loc.getZ());
    }

    protected void moveTo(int x, int y, int z) {
        if (!actor.isMovementDisabled()) {
            clientMovingToPawnOffset = 0;

            if (walk(null, x, y, z, 0)) {
                actor.broadcastMoveToLocation();
            }
        } else {
            clientActionFailed();
        }
    }

    /** @return {@code false} when the way is not known yet: nothing is to be shown, the order comes again */
    private boolean walk(WorldObject pawn, int x, int y, int z, int offset) {
        if (actor.moveToLocation(x, y, z, offset)) {
            Routes.stopAwaiting(actor);
            return true;
        }
        // First: the order may be given again at once, and is no repeated one then.
        clientMovingToPawnOffset = 0;
        Routes.await(actor, pawn, new GeoPoint(x, y, z), offset);
        return false;
    }

    public void clientStopMoving(Location loc) {
        if (actor.isMoving()) {
            actor.stopMove(loc);
        }

        Routes.stopAwaiting(actor);
        clientMovingToPawnOffset = 0;
    }

    protected void clientStoppedMoving() {
        if (clientMovingToPawnOffset > 0) {
            clientMovingToPawnOffset = 0;
            Replication.emitMovement(actor, MovementStopped.of(actor));
        }
    }

    public void setAutoAttacking(boolean isAutoAttacking) {
        if (actor.isSummon()) {
            final Summon summon = actor.asSummon();
            if (summon.getOwner() != null) {
                summon.getOwner().getAI().setAutoAttacking(isAutoAttacking);
            }
            return;
        }

        autoAttacking = isAutoAttacking;
    }

    public void clientStartAutoAttack() {
        if ((actor instanceof Npc npc) && (!npc.isAttackable() || npc.isCoreAIDisabled())) {
            return;
        }

        if (actor.isSummon()) {
            final Summon summon = actor.asSummon();
            if (summon.getOwner() != null) {
                summon.getOwner().getAI().clientStartAutoAttack();
            }
            return;
        }

        if (!autoAttacking) {
            if (actor instanceof Player player) {
                if (player.hasSummon()) {
                    final Summon summon = player.getSummon();
                    Replication.emit(summon, AttackStanceChanged.begun(summon));
                }
            }

            Replication.emit(actor, AttackStanceChanged.begun(actor));
            setAutoAttacking(true);
        }

        AttackStanceTaskManager.getInstance().addAttackStanceTask(actor);
    }

    public void clientStopAutoAttack() {
        if (actor.isSummon()) {
            final Summon summon = actor.asSummon();
            if (summon.getOwner() != null) {
                summon.getOwner().getAI().clientStopAutoAttack();
            }
            return;
        }

        if (actor.isPlayer()) {
            if (!AttackStanceTaskManager.getInstance().hasAttackStanceTask(actor) && isAutoAttacking()) {
                AttackStanceTaskManager.getInstance().addAttackStanceTask(actor);
            }
        } else if (autoAttacking) {
            Replication.emit(actor, AttackStanceChanged.over(actor));
            setAutoAttacking(false);
        }
    }

    protected void clientNotifyDead() {
        Replication.sendStatus(actor);
        Replication.emit(actor, RestartPoints.offer(actor));

        intention = Intention.IDLE;
        target = null;
        castTarget = null;
        attackTarget = null;

        stopFollow();
    }

    public void describeStateTo(Collection<Player> viewers) {
        WorldPartition.assertOwner();
        if (actor.isMoving()) {
            Replication.tell(
                    actor,
                    viewers,
                    (clientMovingToPawnOffset != 0) && isFollowing()
                            ? MovementStarted.toward(actor, followTarget, clientMovingToPawnOffset)
                            : MovementStarted.of(actor));
        }
    }

    public boolean isFollowing() {
        return (followTarget != null)
                && ((intention == Intention.FOLLOW)
                        || CreatureFollowTaskManager.getInstance().isFollowing(actor));
    }

    public void startFollow(WorldObject target) {
        startFollow(target, -1);
    }

    public void startFollow(WorldObject target, int range) {
        stopFollow();
        followTarget = target;
        if (range == -1) {
            CreatureFollowTaskManager.getInstance().addNormalFollow(actor, range);
        } else {
            CreatureFollowTaskManager.getInstance().addAttackFollow(actor, range);
        }
    }

    public void stopFollow() {
        CreatureFollowTaskManager.getInstance().remove(actor);
        followTarget = null;
    }

    public void stopAITask() {
        stopFollow();
    }

    @Override
    public String toString() {
        return "Actor: " + actor;
    }
}
