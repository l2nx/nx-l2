/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.GameTime;
import app.l2nx.highfive.combat.FakeDeaths;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Defender;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.combat.Hostility;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * The guards of a castle, a fort and a conquerable hall. They attack on sight whom {@link Defender#spares} does not spare,
 * and leave their place for an enemy up to {@link #LEASH}.
 */
public class SiegeGuardAI extends CreatureAI implements Runnable {
    static final int THINK_PERIOD = 1_000;
    private static final int PATIENCE = 300; // Game ticks, 30 seconds.
    private static final int CALM = -25;

    /** How far an enemy may be from the place of the guard. */
    private static final int LEASH = 1_800;

    /** A guard does not jump off its tower. */
    private static final int STOREY = 170;

    private static final int LONG_RANGE = 70;
    private static final int CLOSE_CAST_PERCENT = 5;

    private static final int HELP_RANGE = 1_000;
    private static final double HURT = 0.6;
    private static final int HEAL_MISSED_PERCENT = 5;

    private final Defender guard;
    private final SelfAnalysis selfAnalysis = new SelfAnalysis();

    private ScheduledFuture<?> aiTask;
    private int attackTimeout = Integer.MAX_VALUE;

    /** Below 0 it attacks nobody on sight: for ten seconds after it has appeared. */
    private int globalAggro = -10;

    private boolean thinking;

    public SiegeGuardAI(Defender guard) {
        super(guard);
        this.guard = guard;
        selfAnalysis.init();
    }

    @Override
    public void run() {
        notifyActionThink();
    }

    /** An archer shoots farther than the range within which others look for enemies. */
    private int sightRange() {
        return Math.max(guard.getAggroRange(), guard.getPhysicalAttackRange());
    }

    boolean attacksOnSight(Playable target) {
        if (target.isAlikeDead() || guard.spares(target.controller())) {
            return false;
        }

        final Player owner = target.controller();
        if ((target.isInvul() && owner.isGM())
                || !owner.getAccessLevel().canTakeAggro()
                || FakeDeaths.isSpared(owner)) {
            return false;
        }

        final Playable seen = target.isSummon() && guard.isInsideRadius3D(owner, 1_000) ? owner : target;
        return (!seen.isSilentMovingAffected() || guard.isInsideRadius2D(seen, 250))
                && Hostility.attacksOnClick(seen, guard)
                && Geo.canSee(guard, seen);
    }

    /** Guards woken by the same crowd think apart from each other: ids are handed out in sequence. */
    static long firstThinkDelay(Creature guard) {
        return 1 + Math.floorMod(guard.getObjectId(), THINK_PERIOD);
    }

    private void startAITask() {
        if (aiTask == null) {
            aiTask = WorldPartition.loop()
                    .scheduleAtFixedRate(this, firstThinkDelay(guard), THINK_PERIOD, TimeUnit.MILLISECONDS);
        }
    }

    @Override
    public void setIntentionIdle() {
        if (!guard.isAlikeDead() && (World.getFirstVisibleObject(guard, Player.class) != null)) {
            setIntentionActive();
            return;
        }

        super.setIntentionIdle();

        if (aiTask != null) {
            aiTask.cancel(true);
            aiTask = null;
        }

        guard.detachAI();
    }

    @Override
    public void setIntentionActive() {
        super.setIntentionActive();
        startAITask();
    }

    @Override
    public void setIntentionRest() {
        super.setIntentionRest();
        startAITask();
    }

    @Override
    public void setIntentionAttack(WorldObject target) {
        renewPatience();
        super.setIntentionAttack(target);
        startAITask();
    }

    @Override
    public void setIntentionCast(Skill skill, WorldObject target) {
        super.setIntentionCast(skill, target);
        startAITask();
    }

    @Override
    public void setIntentionMoveTo(ILocational destination) {
        super.setIntentionMoveTo(destination);
        startAITask();
    }

    @Override
    public void setIntentionFollow(WorldObject target) {
        super.setIntentionFollow(target);
        startAITask();
    }

    @Override
    public void setIntentionPickUp(WorldObject item) {
        super.setIntentionPickUp(item);
        startAITask();
    }

    @Override
    public void setIntentionInteract(WorldObject object) {
        super.setIntentionInteract(object);
        startAITask();
    }

    private void renewPatience() {
        attackTimeout = PATIENCE + GameTime.ticks();
    }

    private void thinkActive() {
        globalAggro -= Integer.signum(globalAggro);
        if (globalAggro < 0) {
            guard.returnHome();
            return;
        }

        World.forEachVisibleObjectInRange(guard, Playable.class, sightRange(), target -> {
            // The hate first: the other check ends in a line of sight.
            if ((guard.getHating(target) == 0) && attacksOnSight(target)) {
                guard.addDamageHate(target, 0, 1);
            }
        });

        final Creature hated = guard.isConfused() ? attackedCreature() : guard.getMostHated();
        if (hated == null) {
            guard.returnHome();
            return;
        }
        if ((guard.getHating(hated) + globalAggro) > 0) {
            run(guard);
            setIntentionAttack(hated);
        }
    }

    private static void run(Defender guard) {
        if (!guard.isRunning()) {
            guard.setRunning();
        }
    }

    private void thinkAttack() {
        if ((attackTimeout < GameTime.ticks()) && guard.isRunning()) {
            guard.setWalking();
            renewPatience();
        }

        final Creature enemy = attackedCreature();
        if ((enemy == null) || enemy.isAlikeDead() || (attackTimeout < GameTime.ticks())) {
            if (enemy != null) {
                guard.stopHating(enemy);
            }
            attackTimeout = Integer.MAX_VALUE;
            setAttackTarget(null);
            setIntentionActive();
            guard.setWalking();
            return;
        }

        if ((guard.getTemplate().getClans() != null) && !enemy.isInvul()) {
            callOrHealOne(enemy);
        }
        fight(enemy);
    }

    /** One guard a turn is called to the fight, or one friend healed. */
    private void callOrHealOne(Creature enemy) {
        final boolean heals = selfAnalysis.hasHealOrResurrect
                && !guard.isAttackDisabled()
                && (guard.getCurrentHp() > (guard.getMaxHp() / 2))
                && (guard.getCurrentMp() > (guard.getMaxMp() / 2));
        // Only a healer looks at the players: at a siege there are thousands of them.
        final Class<? extends Creature> sought = selfAnalysis.hasHealOrResurrect ? Creature.class : Npc.class;
        for (Creature near : World.getVisibleObjectsInRange(guard, sought, HELP_RANGE)) {
            if (near instanceof Npc npc) {
                if (!npc.isInMyClan(guard)) {
                    continue;
                }
                if (isFreeToCome(npc, enemy)) {
                    npc.getAI().notifyActionAggression(enemy, 1);
                    return;
                }
            } else if (!(near instanceof Player player) || !guard.spares(player)) {
                continue;
            }
            if (heals && heal(near)) {
                return;
            }
        }
    }

    private static boolean isFreeToCome(Npc npc, Creature enemy) {
        final Intention busy = npc.getAI().getIntention();
        return !npc.isDead()
                && ((busy == Intention.IDLE) || (busy == Intention.ACTIVE))
                && (Math.abs(enemy.getZ() - npc.getZ()) < 600)
                && enemy.isInsideRadius3D(npc, 1_500)
                && Geo.canSee(npc, enemy);
    }

    private boolean heal(Creature friend) {
        if ((friend.getCurrentHp() >= (friend.getMaxHp() * HURT)) || !friend.isInCombat()) {
            return false;
        }

        for (Skill skill : selfAnalysis.healSkills) {
            if ((guard.getCurrentMp() < skill.getMpConsume())
                    || guard.isSkillDisabled(skill)
                    || !LocationUtil.checkIfInRange(skill.getCastRange(), guard, friend, true)
                    || (ClockBridge.random().nextInt(100) < HEAL_MISSED_PERCENT)) {
                continue;
            }
            if (!Geo.canSee(guard, friend)) {
                return false;
            }
            castAt(friend, skill);
            return true;
        }
        return false;
    }

    private void castAt(Creature target, Skill skill) {
        final WorldObject before = guard.getTarget();
        guard.setTarget(target);
        clientStopMoving(null);
        guard.doCast(skill);
        guard.setTarget(before);
    }

    private void fight(Creature enemy) {
        guard.setTarget(enemy);
        if ((enemy instanceof Playable playable) && guard.spares(playable.controller())) {
            forget(enemy);
            return;
        }

        // It remembers an enemy behind a wall and walks up to it, as a monster does, when nobody it hates is in sight.
        // Whether retail guards do is not known.
        final boolean seen = Geo.canSee(guard, enemy);
        if (!seen) {
            final Creature other = mostHatedInSight();
            if (other != null) {
                setAttackTarget(other);
                fight(other);
                return;
            }
            if (selfAnalysis.healer || !isOnMyStorey(enemy) || !canWalk()) {
                forget(enemy);
                return;
            }
        }

        final double distance = guard.calculateDistance2D(enemy);
        final int reach = guard.getPhysicalAttackRange()
                + guard.getTemplate().getCollisionRadius()
                + enemy.getTemplate().getCollisionRadius()
                + (enemy.isMoving() ? 50 : 0);
        if (seen && (distance <= reach)) {
            hit(enemy, distance);
        } else if (!seen || guard.isMuted() || !cast(enemy, distance, LONG_RANGE)) {
            approach(enemy, distance, seen, reach);
        }
    }

    private void hit(Creature enemy, double distance) {
        final Creature hated = guard.isConfused() ? enemy : guard.getMostHated();
        if (hated == null) {
            setIntentionActive();
            return;
        }

        renewPatience();
        if (!guard.isMuted()
                && (ClockBridge.random().nextInt(100) <= CLOSE_CAST_PERCENT)
                && cast(enemy, distance, -1)) {
            return;
        }
        if (!selfAnalysis.healer) {
            guard.doAttack((hated != enemy) && Geo.canSee(guard, hated) ? hated : enemy);
        }
    }

    /** The first skill that reaches the enemy and has a range over the given one; a heal or a buff goes to itself. */
    private boolean cast(Creature enemy, double distance, int over) {
        for (Skill skill : guard.getAllSkills()) {
            final int range = skill.getCastRange();
            if (skill.isPassive()
                    || (range <= over)
                    || (range < distance)
                    || guard.isSkillDisabled(skill)
                    || (guard.getCurrentMp() < guard.getStat().getMpConsume(skill))) {
                continue;
            }

            final boolean heals = skill.hasEffectType(EffectType.HEAL);
            if (heals && (guard.getCurrentHp() > (int) (guard.getMaxHp() / 1.5))) {
                return false;
            }
            final boolean buffs = skill.isContinuous() && !skill.isDebuff();
            if (buffs && guard.isAffectedBySkill(skill.getId())) {
                continue;
            }
            castAt(heals || buffs ? guard : enemy, skill);
            return true;
        }
        return false;
    }

    private void approach(Creature enemy, double distance, boolean seen, int reach) {
        if (!guard.isAttackingNow() && (guard.getRunSpeed() == 0) && guard.isInSurroundingRegion(enemy)) {
            guard.setTarget(null);
            setIntentionIdle();
            return;
        }
        if (guard.getSpawn() == null) {
            return;
        }
        if ((distance > 100) && !isOnMyLeash(enemy) && guard.isInSurroundingRegion(enemy)) {
            // Remembered, it would be attacked again in the next turn, and the guard would never go home.
            forget(enemy);
            return;
        }
        if (selfAnalysis.healer || !isOnMyStorey(enemy) || !canWalk()) {
            return;
        }

        final int range = selfAnalysis.mage ? selfAnalysis.maxCastRange - 50 : reach;
        moveToPawn(enemy, !seen ? 0 : enemy.isMoving() ? range - 70 : range);
    }

    private void forget(Creature enemy) {
        guard.stopHating(enemy);
        guard.setTarget(null);
        setIntentionIdle();
    }

    private Creature mostHatedInSight() {
        return guard.getMostHatedAttacker(attacker ->
                guard.isInSurroundingRegion(attacker) && guard.hates(attacker) && Geo.canSee(guard, attacker));
    }

    private boolean canWalk() {
        return (guard.getRunSpeed() > 0) && (guard.getWalkSpeed() > 0);
    }

    private boolean isOnMyStorey(Creature enemy) {
        return Math.abs(guard.getZ() - enemy.getZ()) < STOREY;
    }

    private boolean isOnMyLeash(Creature enemy) {
        return enemy.calculateDistance2D(guard.getSpawn()) <= LEASH;
    }

    @Override
    public void notifyActionThink() {
        if (thinking || guard.isTeleporting() || guard.isCastingNow() || guard.isAllSkillsDisabled()) {
            return;
        }

        thinking = true;
        try {
            if (getIntention() == Intention.ACTIVE) {
                thinkActive();
            } else if (getIntention() == Intention.ATTACK) {
                thinkAttack();
            }
        } finally {
            thinking = false;
        }
    }

    @Override
    public void notifyActionAttacked(WorldObject object) {
        final Creature attacker = object == null ? null : object.asCreature();
        if (attacker == null) {
            return;
        }

        renewPatience();
        globalAggro = Math.max(globalAggro, 0);
        guard.addDamageHate(attacker, 0, 1);
        run(guard);
        if (getIntention() != Intention.ATTACK) {
            setIntentionAttack(attacker);
        }

        super.notifyActionAttacked(attacker);
    }

    /** @param object {@code null} to lower the hate of all by {@code aggro} */
    @Override
    public void notifyActionAggression(WorldObject object, int aggro) {
        final Creature target = object == null ? null : object.asCreature();
        if (target == null) {
            if (aggro < 0) {
                calmDown(aggro);
            }
            return;
        }

        guard.addDamageHate(target, 0, aggro);
        if (guard.getHating(target) <= 0) {
            if (guard.getMostHated() == null) {
                forgetAll();
            }
            return;
        }

        if (getIntention() != Intention.ATTACK) {
            run(guard);
            if ((guard.getSpawn() != null) && isOnMyLeash(target)) {
                setIntentionAttack(target);
            }
        }
    }

    private void calmDown(int aggro) {
        final Creature mostHated = guard.getMostHated();
        if (mostHated == null) {
            globalAggro = CALM;
            return;
        }

        guard.addHateToAttackers(aggro);
        if (guard.getHating(mostHated) <= 0) {
            forgetAll();
        }
    }

    private void forgetAll() {
        globalAggro = CALM;
        guard.clearAggroList();
        setIntentionIdle();
    }

    @Override
    public void stopAITask() {
        if (aiTask != null) {
            aiTask.cancel(false);
            aiTask = null;
        }

        guard.detachAI();
        super.stopAITask();
    }
}
