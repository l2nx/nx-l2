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
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Attackable;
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
import java.util.Collection;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * This class manages AI of Attackable.
 */
public class SiegeGuardAI extends CreatureAI implements Runnable {
    static final int THINK_PERIOD = 1_000;
    private static final int MAX_ATTACK_TIMEOUT = 300; // int ticks, i.e. 30 seconds

    /** The Attackable AI task executed every 1s (call onActionThink method) */
    private ScheduledFuture<?> aiTask;

    /** For attack AI, analysis of mob and its targets */
    private final SelfAnalysis selfAnalysis = new SelfAnalysis();
    // private TargetAnalysis _mostHatedAnalysis = new TargetAnalysis();

    /** The delay after which the attacked is stopped */
    private int attackTimeout;

    /** The Attackable aggro counter */
    private int globalAggro;

    /** The flag used to indicate that a thinking action is in progress */
    private boolean thinking; // to prevent recursive thinking

    private final int attackRange;

    /**
     * Constructor of AttackableAI.
     * @param creature the creature
     */
    public SiegeGuardAI(Defender creature) {
        super(creature);
        selfAnalysis.init();
        attackTimeout = Integer.MAX_VALUE;
        globalAggro = -10; // 10 seconds timeout of ATTACK after respawn.
        attackRange = actor.getPhysicalAttackRange();
    }

    @Override
    public void run() {
        // Launch actions corresponding to the Action Think.
        notifyActionThink();
    }

    /**
     * <b><u>Actor is a GuardInstance</u>:</b>
     * <ul>
     * <li>The target isn't a Folk or a Door</li>
     * <li>The target isn't dead, isn't invulnerable, isn't in silent moving mode AND too far (>100)</li>
     * <li>The target is in the actor Aggro range and is at the same height</li>
     * <li>The Player target has karma (=PK)</li>
     * <li>The Monster target is aggressive</li>
     * </ul>
     * <br>
     * <b><u>Actor is a SiegeGuard</u>:</b>
     * <ul>
     * <li>The target isn't a Folk or a Door</li>
     * <li>The target isn't dead, isn't invulnerable, isn't in silent moving mode AND too far (>100)</li>
     * <li>The target is in the actor Aggro range and is at the same height</li>
     * <li>A siege is in progress</li>
     * <li>The Player target isn't a Defender</li>
     * </ul>
     * <br>
     * <b><u>Actor is a FriendlyMob</u>:</b>
     * <ul>
     * <li>The target isn't a Folk, a Door or another Npc</li>
     * <li>The target isn't dead, isn't invulnerable, isn't in silent moving mode AND too far (>100)</li>
     * <li>The target is in the actor Aggro range and is at the same height</li>
     * <li>The Player target has karma (=PK)</li>
     * </ul>
     * <br>
     * <b><u>Actor is a Monster</u>:</b>
     * <ul>
     * <li>The target isn't a Folk, a Door or another Npc</li>
     * <li>The target isn't dead, isn't invulnerable, isn't in silent moving mode AND too far (>100)</li>
     * <li>The target is in the actor Aggro range and is at the same height</li>
     * <li>The actor is Aggressive</li>
     * </ul>
     * @param target The targeted WorldObject
     * @return True if the target is autoattackable (depends on the actor type).
     */
    protected boolean autoAttackCondition(Creature target) {
        // Check if the target isn't another guard, folk or a door.
        if ((target == null)
                || (target instanceof Defender)
                || target.isNpc()
                || target.isDoor()
                || target.isAlikeDead()) {
            return false;
        }

        // Check if the target isn't invulnerable.
        if (target.isInvul()
                && ((target.isPlayer() && target.isGM())
                        || (target.isSummon() && target.asSummon().getOwner().isGM()))) {
            return false;
        }

        // Get the owner if the target is a summon.
        Creature currentTarget = target;
        if (currentTarget.isSummon()) {
            final Player owner = currentTarget.asSummon().getOwner();
            if (actor.isInsideRadius3D(owner, 1000)) {
                currentTarget = owner;
            }
        }

        // Check if the target isn't in silent move mode AND too far (>100).
        if (currentTarget.isPlayable()
                && currentTarget.asPlayable().isSilentMovingAffected()
                && !actor.isInsideRadius2D(currentTarget, 250)) {
            return false;
        }

        // Los Check Here
        return (Hostility.attacksOnClick(currentTarget, actor) && Geo.canSee(actor, currentTarget));
    }

    /** Guards woken by the same crowd think apart from each other: ids are handed out in sequence. */
    static long firstThinkDelay(Creature guard) {
        return 1 + Math.floorMod(guard.getObjectId(), THINK_PERIOD);
    }

    private void startAITask() {
        if (aiTask == null) {
            aiTask = WorldPartition.loop()
                    .scheduleAtFixedRate(this, firstThinkDelay(actor), THINK_PERIOD, TimeUnit.MILLISECONDS);
        }
    }

    private boolean shouldPromoteIdleToActive() {
        if (actor.isAlikeDead()) {
            return false;
        }

        return World.getFirstVisibleObject(actor.asAttackable(), Player.class) != null;
    }

    @Override
    public void setIntentionIdle() {
        if (shouldPromoteIdleToActive()) {
            setIntentionActive();
            return;
        }

        super.setIntentionIdle();

        // Stop AI task and detach AI from NPC.
        if (aiTask != null) {
            aiTask.cancel(true);
            aiTask = null;
        }

        // Cancel the AI
        actor.detachAI();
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

    /**
     * Manage the Attack Intention : Stop current Attack (if necessary), Calculate attack timeout, Start a new Attack and Launch Think Action.
     * @param target The WorldObject to attack
     */
    @Override
    public void setIntentionAttack(WorldObject target) {
        // Calculate the attack timeout.
        attackTimeout = MAX_ATTACK_TIMEOUT + GameTime.ticks();

        // Manage the Attack Intention : Stop current Attack (if necessary), Start a new Attack and Launch Think Action.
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

    /**
     * Manage AI standard thinks of a Attackable (called by onActionThink).<br>
     * <br>
     * <b><u>Actions</u>:</b>
     * <ul>
     * <li>Update every 1s the globalAggro counter to come close to 0</li>
     * <li>If the actor is Aggressive and can attack, add all autoAttackable Creature in its Aggro Range to its _aggroList, chose a target and order to attack it</li>
     * <li>If the actor can't attack, order to it to return to its home location</li>
     * </ul>
     */
    private void thinkActive() {
        final Attackable npc = actor.asAttackable();

        // Update every 1s the globalAggro counter to come close to 0.
        if (globalAggro != 0) {
            if (globalAggro < 0) {
                globalAggro++;
            } else {
                globalAggro--;
            }
        }

        // Add all autoAttackable Creature in Attackable Aggro Range to its _aggroList with 0 damage and 1 hate.
        // A Attackable isn't aggressive during 10s after its spawn because globalAggro is set to -10.
        if (globalAggro >= 0) {
            World.forEachVisibleObjectInRange(npc, Playable.class, attackRange, target -> {
                // The hate first: the other check ends in a line of sight.
                if ((npc.getHating(target) == 0) && autoAttackCondition(target)) {
                    npc.addDamageHate(target, 0, 1);
                }
            });

            // Chose a target from its aggroList.
            final Creature hated = actor.isConfused() ? getAttackTarget() : npc.getMostHated();

            // Order to the Attackable to attack the target.
            if (hated != null) {
                // Get the hate level of the Attackable against this Creature target contained in _aggroList.
                final long aggro = npc.getHating(hated);
                if ((aggro + globalAggro) > 0) {
                    // Set the Creature movement type to run and send Server->Client packet ChangeMoveType to all others
                    // Player.
                    if (!actor.isRunning()) {
                        actor.setRunning();
                    }

                    // Set the AI Intention to ATTACK.
                    setIntentionAttack(hated);
                }

                return;
            }
        }

        // Order to the Defender to return to its home location because there's no target to attack.
        ((Defender) actor).returnHome();
    }

    /**
     * Manage AI attack thinks of a Attackable (called by onActionThink).<br>
     * <br>
     * <b><u>Actions</u>:</b>
     * <ul>
     * <li>Update the attack timeout if actor is running</li>
     * <li>If target is dead or timeout is expired, stop this attack and set the Intention to ACTIVE</li>
     * <li>Call all WorldObject of its Faction inside the Faction Range</li>
     * <li>Chose a target and order to attack it with magic skill or physical attack</li>
     * </ul>
     * TODO: Manage casting rules to healer mobs (like Ant Nurses)
     */
    private void thinkAttack() {
        if ((attackTimeout < GameTime.ticks()) && actor.isRunning()) {
            // Set the actor movement type to walk and send Server->Client packet ChangeMoveType to all others Player.
            actor.setWalking();

            // Calculate a new attack timeout.
            attackTimeout = MAX_ATTACK_TIMEOUT + GameTime.ticks();
        }

        final Creature attackTarget = getAttackTarget();

        // Check if target is dead or if timeout is expired to stop this attack.
        if ((attackTarget == null) || attackTarget.isAlikeDead() || (attackTimeout < GameTime.ticks())) {
            // Stop hating this target after the attack timeout or if target is dead.
            if (attackTarget != null) {
                actor.asAttackable().stopHating(attackTarget);
            }

            // Cancel target and timeout.
            attackTimeout = Integer.MAX_VALUE;
            setAttackTarget(null);

            // Set the AI Intention to ACTIVE.
            setIntentionActive();
            actor.setWalking();
            return;
        }

        factionNotifyAndSupport();
        attackPrepare();
    }

    private void factionNotifyAndSupport() {
        final Creature target = getAttackTarget();

        // Call all WorldObject of its Faction inside the Faction Range.
        if ((actor.asNpc().getTemplate().getClans() == null) || (target == null) || target.isInvul()) {
            return;
        }

        // Go through all Creature that belong to its faction.
        // for (Creature creature :
        // _actor.getKnownList().getKnownCharactersInRadius(_actor.asNpc().getFactionRange()+_actor.getTemplate().collisionRadius))
        // Only a healer looks at the players: at a siege there are thousands of them.
        final Class<? extends Creature> sought = selfAnalysis.hasHealOrResurrect ? Creature.class : Npc.class;
        for (Creature creature : World.getVisibleObjectsInRange(actor, sought, 1000)) {
            if (!(creature instanceof Npc)) {
                if (selfAnalysis.hasHealOrResurrect
                        && (creature instanceof Player player)
                        && (actor.asNpc().getCastle().getSiege().checkIsDefender(player.getClan())) //
                        && !actor.isAttackDisabled()
                        && (creature.getCurrentHp() < (creature.getMaxHp() * 0.6))
                        && (actor.getCurrentHp() > (actor.getMaxHp() / 2))
                        && (actor.getCurrentMp() > (actor.getMaxMp() / 2))
                        && creature.isInCombat()) {
                    for (Skill sk : selfAnalysis.healSkills) {
                        if ((actor.getCurrentMp() < sk.getMpConsume())
                                || actor.isSkillDisabled(sk)
                                || !LocationUtil.checkIfInRange(sk.getCastRange(), actor, creature, true)) {
                            continue;
                        }

                        final int chance = 5;
                        if (chance >= ClockBridge.random().nextInt(100)) {
                            continue;
                        }

                        if (!Geo.canSee(actor, creature)) {
                            break;
                        }

                        final WorldObject oldTarget = actor.getTarget();
                        actor.setTarget(creature);
                        clientStopMoving(null);
                        actor.doCast(sk);
                        actor.setTarget(oldTarget);
                        return;
                    }
                }
                continue;
            }

            final Npc npc = creature.asNpc();
            if (!npc.isInMyClan(actor.asNpc())) {
                continue;
            }

            if (npc.getAI() != null) // TODO: possibly check not needed
            {
                if (!npc.isDead()
                        && (Math.abs(target.getZ() - npc.getZ()) < 600)
                        && ((npc.getAI().intention == Intention.IDLE) || (npc.getAI().intention == Intention.ACTIVE))
                        && target.isInsideRadius3D(npc, 1500)
                        && Geo.canSee(npc, target)) {
                    // Notify the WorldObject AI with AGGRESSION.
                    npc.getAI().notifyActionAggression(getAttackTarget(), 1);
                    return;
                }

                // heal friends
                if (selfAnalysis.hasHealOrResurrect
                        && !actor.isAttackDisabled()
                        && (npc.getCurrentHp() < (npc.getMaxHp() * 0.6))
                        && (actor.getCurrentHp() > (actor.getMaxHp() / 2))
                        && (actor.getCurrentMp() > (actor.getMaxMp() / 2))
                        && npc.isInCombat()) {
                    for (Skill sk : selfAnalysis.healSkills) {
                        if ((actor.getCurrentMp() < sk.getMpConsume())
                                || actor.isSkillDisabled(sk)
                                || !LocationUtil.checkIfInRange(sk.getCastRange(), actor, npc, true)) {
                            continue;
                        }

                        final int chance = 4;
                        if (chance >= ClockBridge.random().nextInt(100)) {
                            continue;
                        }

                        if (!Geo.canSee(actor, npc)) {
                            break;
                        }

                        final WorldObject oldTarget = actor.getTarget();
                        actor.setTarget(npc);
                        clientStopMoving(null);
                        actor.doCast(sk);
                        actor.setTarget(oldTarget);
                        return;
                    }
                }
            }
        }
    }

    private void attackPrepare() {
        // Get all information needed to choose between physical or magical attack.
        Collection<Skill> skills = null;
        double distance = 0;
        int range = 0;
        Creature attackTarget = getAttackTarget();

        try {
            actor.setTarget(attackTarget);
            skills = actor.getAllSkills();
            distance = actor.calculateDistance2D(attackTarget);
            range = actor.getPhysicalAttackRange()
                    + actor.getTemplate().getCollisionRadius()
                    + attackTarget.getTemplate().getCollisionRadius();
            if (attackTarget.isMoving()) {
                range += 50;
            }
        } catch (NullPointerException e) {
            actor.setTarget(null);
            setIntentionIdle();
            return;
        }

        // never attack defenders
        final Defender sGuard = (Defender) actor;
        if ((attackTarget instanceof Player player)
                && (sGuard.getConquerableHall() == null)
                && sGuard.getCastle().getSiege().checkIsDefender(player.getClan())) {
            // Cancel the target
            sGuard.stopHating(attackTarget);
            actor.setTarget(null);
            setIntentionIdle();
            return;
        }

        // It remembers an enemy behind a wall and walks up to it, as a monster does, when nobody it hates is in sight.
        // Whether retail guards do is not known.
        final boolean seen = Geo.canSee(actor, attackTarget);
        if (!seen) {
            final Creature other = mostHatedInSight(sGuard);
            if (other != null) {
                setAttackTarget(other);
                attackPrepare();
                return;
            }
            if (selfAnalysis.healer || !canWalkUpTo(sGuard, attackTarget)) {
                sGuard.stopHating(attackTarget);
                actor.setTarget(null);
                setIntentionIdle();
                return;
            }
        }
        final boolean withinReach = seen && (distance <= range);
        if (!actor.isMuted() && !withinReach) {
            // Check for long ranged skills and heal/buff skills.
            for (Skill sk : skills) {
                final int castRange = sk.getCastRange();
                if (seen
                        && (distance <= castRange)
                        && (castRange > 70)
                        && !actor.isSkillDisabled(sk)
                        && (actor.getCurrentMp() >= actor.getStat().getMpConsume(sk))
                        && !sk.isPassive()) {
                    final WorldObject oldTarget = actor.getTarget();
                    if ((sk.isContinuous() && !sk.isDebuff()) || sk.hasEffectType(EffectType.HEAL)) {
                        if (sk.hasEffectType(EffectType.HEAL)
                                && (actor.getCurrentHp() > (int) (actor.getMaxHp() / 1.5))) {
                            break;
                        }

                        boolean useSkillSelf = true;
                        if (sk.isContinuous() && !sk.isDebuff() && actor.isAffectedBySkill(sk.getId())) {
                            useSkillSelf = false;
                        }

                        if (useSkillSelf) {
                            actor.setTarget(actor);
                        }
                    }

                    clientStopMoving(null);
                    actor.doCast(sk);
                    actor.setTarget(oldTarget);
                    return;
                }
            }

            // Check if the SiegeGuard is attacking, knows the target and can't run.
            if (!(actor.isAttackingNow())
                    && (actor.getRunSpeed() == 0)
                    && (actor.isInSurroundingRegion(attackTarget))) {
                // Cancel the target
                actor.setTarget(null);
                setIntentionIdle();
            } else if (sGuard.getSpawn() != null) {
                final double dx = actor.getX() - attackTarget.getX();
                final double dy = actor.getY() - attackTarget.getY();
                final double dz = actor.getZ() - attackTarget.getZ();
                final double homeX = attackTarget.getX() - sGuard.getSpawn().getX();
                final double homeY = attackTarget.getY() - sGuard.getSpawn().getY();

                // Check if the SiegeGuard isn't too far from it's home location.
                if ((((dx * dx) + (dy * dy)) > 10000)
                        && (((homeX * homeX) + (homeY * homeY)) > 3240000) // 1800 * 1800
                        && (actor.isInSurroundingRegion(attackTarget))) {
                    // Remembered, it would be attacked again in the next turn, and the guard would never go home.
                    sGuard.stopHating(attackTarget);
                    actor.setTarget(null);
                    setIntentionIdle();
                }

                // Temporary hack for preventing guards jumping off towers,
                // before replacing this with effective geodata checks and AI modification
                else if ((dz * dz) < (170 * 170)) // normally 130 if guard z coordinates correct
                {
                    if (selfAnalysis.healer) {
                        return;
                    }

                    if (selfAnalysis.mage) {
                        range = selfAnalysis.maxCastRange - 50;
                    }

                    moveToPawn(attackTarget, distanceToKeep(attackTarget, range, seen));
                }
            }
        } else {
            if (actor.isMuted() && !withinReach && !selfAnalysis.healer) {
                // Temporary hack for preventing guards jumping off towers,
                // before replacing this with effective geodata checks and AI modification
                final double dz = actor.getZ() - attackTarget.getZ();
                if ((dz * dz) < (170 * 170)) // normally 130 if guard z coordinates correct
                {
                    if (selfAnalysis.mage) {
                        range = selfAnalysis.maxCastRange - 50;
                    }

                    moveToPawn(attackTarget, distanceToKeep(attackTarget, range, seen));
                }
                return;
            }

            if (withinReach) {
                final Creature hated =
                        actor.isConfused() ? attackTarget : actor.asAttackable().getMostHated();
                if (hated == null) {
                    setIntentionActive();
                    return;
                }

                if ((hated != attackTarget) && Geo.canSee(actor, hated)) {
                    attackTarget = hated;
                }

                attackTimeout = MAX_ATTACK_TIMEOUT + GameTime.ticks();

                // check for close combat skills && heal/buff skills
                if (!actor.isMuted() && (ClockBridge.random().nextInt(100) <= 5)) {
                    for (Skill sk : skills) {
                        final int castRange = sk.getCastRange();
                        if ((castRange >= distance)
                                && !sk.isPassive()
                                && (actor.getCurrentMp() >= actor.getStat().getMpConsume(sk))
                                && !actor.isSkillDisabled(sk)) {
                            final WorldObject oldTarget = actor.getTarget();
                            if ((sk.isContinuous() && !sk.isDebuff()) || sk.hasEffectType(EffectType.HEAL)) {
                                if (sk.hasEffectType(EffectType.HEAL)
                                        && (actor.getCurrentHp() > (int) (actor.getMaxHp() / 1.5))) {
                                    break;
                                }

                                boolean useSkillSelf = true;
                                if (sk.isContinuous() && !sk.isDebuff() && actor.isAffectedBySkill(sk.getId())) {
                                    useSkillSelf = false;
                                }

                                if (useSkillSelf) {
                                    actor.setTarget(actor);
                                }
                            }

                            clientStopMoving(null);
                            actor.doCast(sk);
                            actor.setTarget(oldTarget);
                            return;
                        }
                    }
                }

                // Finally, do the physical attack itself.
                if (!selfAnalysis.healer) {
                    actor.doAttack(attackTarget);
                }
            }
        }
    }

    /** Whom it has forgotten stays on the list with no hate, also where he has left the world. */
    static Creature mostHatedInSight(Defender guard) {
        return guard.getMostHatedAttacker(attacker -> guard.isInSurroundingRegion(attacker)
                && (guard.getHating(attacker) > 0)
                && Geo.canSee(guard, attacker));
    }

    /** Not down from its tower, and not at all when it never walks. */
    static boolean canWalkUpTo(Defender guard, Creature enemy) {
        return (Math.abs(guard.getZ() - enemy.getZ()) < 170) && (guard.getRunSpeed() > 0) && (guard.getWalkSpeed() > 0);
    }

    static int distanceToKeep(Creature enemy, int range, boolean seen) {
        if (!seen) {
            return 0;
        }
        return enemy.isMoving() ? range - 70 : range;
    }

    /**
     * Manage AI thinking actions of a Attackable.
     */
    @Override
    public void notifyActionThink() {
        // if(getIntention() != Intention.IDLE && (!_actor.isSpawned() || !_actor.hasAI() || !_actor.isKnownPlayers()))
        // setIntentionIdle();

        // Check if the thinking action is already in progress.
        if (thinking || actor.isCastingNow() || actor.isAllSkillsDisabled()) {
            return;
        }

        // Start thinking action
        thinking = true;

        try {
            // Manage AI thinks of a Attackable.
            if (getIntention() == Intention.ACTIVE) {
                thinkActive();
            } else if (getIntention() == Intention.ATTACK) {
                thinkAttack();
            }
        } finally {
            // Stop thinking action
            thinking = false;
        }
    }

    /**
     * Launch actions corresponding to the Action Attacked.<br>
     * <br>
     * <b><u>Actions</u>:</b>
     * <ul>
     * <li>Init the attack : Calculate the attack timeout, Set the globalAggro to 0, Add the attacker to the actor _aggroList</li>
     * <li>Set the Creature movement type to run and send Server->Client packet ChangeMoveType to all others Player</li>
     * <li>Set the Intention to ATTACK</li>
     * </ul>
     * @param attackerObj The WorldObject that attacks the actor
     */
    @Override
    public void notifyActionAttacked(WorldObject attackerObj) {
        if (attackerObj == null) {
            return;
        }

        final Creature attacker = attackerObj.asCreature();
        if (attacker == null) {
            return;
        }

        // Calculate the attack timeout.
        attackTimeout = MAX_ATTACK_TIMEOUT + GameTime.ticks();

        // Set the globalAggro to 0 to permit attack even just after spawn.
        if (globalAggro < 0) {
            globalAggro = 0;
        }

        // Add the attacker to the _aggroList of the actor.
        actor.asAttackable().addDamageHate(attacker, 0, 1);

        // Set the Creature movement type to run and send Server->Client packet ChangeMoveType to all others Player.
        if (!actor.isRunning()) {
            actor.setRunning();
        }

        // Set the Intention to ATTACK.
        if (getIntention() != Intention.ATTACK) {
            setIntentionAttack(attacker);
        }

        super.notifyActionAttacked(attacker);
    }

    /**
     * Launch actions corresponding to the Action Aggression.<br>
     * <br>
     * <b><u>Actions</u>:</b>
     * <ul>
     * <li>Add the target to the actor _aggroList or update hate if already present</li>
     * <li>Set the actor Intention to ATTACK (if actor is GuardInstance check if it isn't too far from its home location)</li>
     * </ul>
     * @param aggro The value of hate to add to the actor against the target
     */
    @Override
    public void notifyActionAggression(WorldObject targetObj, int aggro) {
        if (actor == null) {
            return;
        }

        final Creature target = targetObj == null ? null : targetObj.asCreature();
        final Attackable me = actor.asAttackable();
        if (target != null) {
            // Add the target to the actor _aggroList or update hate if already present.
            me.addDamageHate(target, 0, aggro);

            // Get the hate of the actor against the target.
            if (me.getHating(target) <= 0) {
                if (me.getMostHated() == null) {
                    globalAggro = -25;
                    me.clearAggroList();
                    setIntentionIdle();
                }
                return;
            }

            // Set the actor AI Intention to ATTACK.
            if (getIntention() != Intention.ATTACK) {
                // Set the Creature movement type to run and send Server->Client packet ChangeMoveType to all others
                // Player.
                if (!actor.isRunning()) {
                    actor.setRunning();
                }

                final Defender sGuard = (Defender) actor;
                final double homeX = target.getX() - sGuard.getSpawn().getX();
                final double homeY = target.getY() - sGuard.getSpawn().getY();

                // Check if the SiegeGuard is not too far from its home location.
                if (((homeX * homeX) + (homeY * homeY)) < 3240000) {
                    setIntentionAttack(target);
                }
            }
        } else {
            // Currently only for setting lower general aggro.
            if (aggro >= 0) {
                return;
            }

            final Creature mostHated = me.getMostHated();
            if (mostHated == null) {
                globalAggro = -25;
                return;
            }

            me.addHateToAttackers(aggro);

            if (me.getHating(mostHated) <= 0) {
                globalAggro = -25;
                me.clearAggroList();
                setIntentionIdle();
            }
        }
    }

    @Override
    public void stopAITask() {
        if (aiTask != null) {
            aiTask.cancel(false);
            aiTask = null;
        }

        actor.detachAI();
        super.stopAITask();
    }
}
