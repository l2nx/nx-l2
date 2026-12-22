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

import app.l2nx.highfive.clock.GameTime;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.movement.Routes;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AutoAttackStart;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AutoAttackStop;
import app.l2nx.highfive.network.protocol.p267.serverpackets.Die;
import app.l2nx.highfive.network.protocol.p267.serverpackets.MoveToLocation;
import app.l2nx.highfive.network.protocol.p267.serverpackets.MoveToPawn;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StopMove;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.taskmanagers.CreatureFollowTaskManager;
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
    private Creature castTarget;

    @Getter
    @Setter(AccessLevel.PROTECTED)
    protected Creature attackTarget;

    @Getter
    protected Creature followTarget;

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
            actor.sendPacket(ActionFailed.STATIC_PACKET);
        }
    }

    public void moveToPawn(WorldObject pawn, int offsetValue) {
        if (!actor.isMovementDisabled() && !actor.isAttackingNow() && !actor.isCastingNow()) {
            int offset = offsetValue;
            if (offset < 10) {
                offset = 10;
            }

            // Throttles repeated calls so MoveToPawn is not sent too often.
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

            actor.moveToLocation(pawn.getX(), pawn.getY(), pawn.getZ(), offset);
            if (actor.isAttackable() && !actor.isMoving()) {
                clientMovingToPawnOffset = 0;
                return;
            }

            if (pawn.isCreature()) {
                // MoveToPawn would take the client all the way to the pawn, also where the path ends before it.
                if (actor.isOnGeodataPath() || Routes.endsShort(actor)) {
                    clientMovingToPawnOffset = 0;
                    actor.broadcastMoveToLocation();
                } else {
                    final WorldRegion region = actor.getWorldRegion();
                    if ((region != null) && region.isActive()) {
                        actor.broadcastPacket(new MoveToPawn(actor, pawn, offset));
                    }
                }
            } else {
                actor.broadcastMoveToLocation();
            }
        } else {
            clientActionFailed();
        }
    }

    public void moveTo(ILocational loc) {
        moveTo(loc.getX(), loc.getY(), loc.getZ());
    }

    protected void moveTo(int x, int y, int z) {
        if (!actor.isMovementDisabled()) {
            clientMovingToPawnOffset = 0;

            actor.moveToLocation(x, y, z, 0);

            actor.broadcastMoveToLocation();
        } else {
            clientActionFailed();
        }
    }

    public void clientStopMoving(Location loc) {
        if (actor.isMoving()) {
            actor.stopMove(loc);
        }

        clientMovingToPawnOffset = 0;
    }

    /**
     * Client has already arrived to target, no need to force StopMove packet.
     */
    protected void clientStoppedMoving() {
        if (clientMovingToPawnOffset > 0) {
            clientMovingToPawnOffset = 0;
            actor.broadcastPacket(new StopMove(actor));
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
        if (actor.isNpc() && (!actor.isAttackable() || actor.isCoreAIDisabled())) {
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
            if (actor.isPlayer()) {
                final Player player = actor.controller();
                if (player.hasSummon()) {
                    final Summon summon = player.getSummon();
                    summon.broadcastPacket(new AutoAttackStart(summon.getObjectId()));
                }
            }

            actor.broadcastPacket(new AutoAttackStart(actor.getObjectId()));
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
            actor.broadcastPacket(new AutoAttackStop(actor.getObjectId()));
            setAutoAttacking(false);
        }
    }

    protected void clientNotifyDead() {
        Replication.sendStatus(actor);
        actor.broadcastPacket(new Die(actor));

        intention = Intention.IDLE;
        target = null;
        castTarget = null;
        attackTarget = null;

        stopFollow();
    }

    public void describeStateToPlayer(Player player) {
        if (actor.isVisibleFor(player) && actor.isMoving()) {
            if ((clientMovingToPawnOffset != 0) && isFollowing()) {
                player.sendPacket(new MoveToPawn(actor, followTarget, clientMovingToPawnOffset));
            } else {
                player.sendPacket(new MoveToLocation(actor));
            }
        }
    }

    public boolean isFollowing() {
        return (followTarget != null)
                && followTarget.isCreature()
                && ((intention == Intention.FOLLOW)
                        || CreatureFollowTaskManager.getInstance().isFollowing(actor));
    }

    public void startFollow(Creature target) {
        startFollow(target, -1);
    }

    public void startFollow(Creature target, int range) {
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
