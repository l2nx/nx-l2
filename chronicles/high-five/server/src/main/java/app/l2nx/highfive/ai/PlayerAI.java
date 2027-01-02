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

import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.loot.GroundItems;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.world.casting.PressedSkills;
import lombok.Getter;

public class PlayerAI extends PlayableAI {
    private boolean thinking; // To prevent recursive thinking.

    /** One intention to cast begins one cast. */
    private boolean castBegun;

    // Saved intention to replay after a CAST completes (typed fields — no IntentionCommand).
    @Getter
    private Intention nextIntention = null;

    private WorldObject savedAttackTarget = null;
    private ILocational savedMoveTo = null;
    private WorldObject savedFollowTarget = null;
    private WorldObject savedPickUpTarget = null;
    private WorldObject savedInteractTarget = null;
    private Skill savedCastSkill = null;
    private WorldObject savedCastTarget = null;

    public PlayerAI(Player player) {
        super(player);
    }

    private void clearSavedIntention() {
        nextIntention = null;
        savedAttackTarget = null;
        savedMoveTo = null;
        savedFollowTarget = null;
        savedPickUpTarget = null;
        savedInteractTarget = null;
        savedCastSkill = null;
        savedCastTarget = null;
    }

    /**
     * Saves the current intention so it can be replayed once the upcoming CAST resolves.
     */
    private void saveCurrentIntentionForCast() {
        nextIntention = intention;
        savedAttackTarget = getAttackTarget();
        savedCastSkill = skill;
        savedCastTarget = getCastTarget();
        // Other typed targets are restored on replay via the same getters when possible.
        savedMoveTo = null;
        savedFollowTarget = getFollowTarget();
        savedPickUpTarget = null;
        savedInteractTarget = null;
    }

    private void replaySavedIntention() {
        if (nextIntention == null) {
            return;
        }

        final Intention intention = nextIntention;
        final WorldObject attackTarget = savedAttackTarget;
        final ILocational moveToLoc = savedMoveTo;
        final WorldObject followTarget = savedFollowTarget;
        final WorldObject pickUpTarget = savedPickUpTarget;
        final WorldObject interactTarget = savedInteractTarget;
        final Skill castSkill = savedCastSkill;
        final WorldObject castTarget = savedCastTarget;
        clearSavedIntention();

        switch (intention) {
            case IDLE: {
                setIntentionIdle();
                break;
            }
            case ACTIVE: {
                setIntentionActive();
                break;
            }
            case REST: {
                setIntentionRest();
                break;
            }
            case ATTACK: {
                setIntentionAttack(attackTarget);
                break;
            }
            case CAST: {
                if (castSkill != null) {
                    setIntentionCast(castSkill, castTarget);
                }
                break;
            }
            case MOVE_TO: {
                if (moveToLoc != null) {
                    setIntentionMoveTo(moveToLoc);
                }
                break;
            }
            case FOLLOW: {
                setIntentionFollow(followTarget);
                break;
            }
            case PICK_UP: {
                setIntentionPickUp(pickUpTarget);
                break;
            }
            case INTERACT: {
                setIntentionInteract(interactTarget);
                break;
            }
        }
    }

    /**
     * Launch actions corresponding to the Action ReadyToAct.<br>
     * <br>
     * <b><u>Actions</u>:</b>
     * <ul>
     * <li>Launch actions corresponding to the Action Think</li>
     * </ul>
     */
    @Override
    public void notifyActionReadyToAct() {
        // Replay any saved intention from before a CAST.
        if (nextIntention != null) {
            replaySavedIntention();
        }

        super.notifyActionReadyToAct();
    }

    /**
     * Launch actions corresponding to the Action Cancel.<br>
     * <br>
     * <b><u>Actions</u>:</b>
     * <ul>
     * <li>Stop an AI Follow Task</li>
     * <li>Launch actions corresponding to the Action Think</li>
     * </ul>
     */
    @Override
    public void notifyActionCancel() {
        final ILocational savedMove = nextIntention == Intention.MOVE_TO ? savedMoveTo : null;
        clearSavedIntention();
        super.notifyActionCancel();

        // A cancel (target died mid-swing) must not swallow a clicked move; death, despawn and detach also cancel.
        if ((savedMove == null) || !canHandleAction() || actor.isAlikeDead()) {
            return;
        }
        if (actor.isAttackingNow()) {
            nextIntention = Intention.MOVE_TO;
            savedMoveTo = savedMove;
        } else {
            setIntentionMoveTo(savedMove);
        }
    }

    /**
     * Finalize the casting of a skill. This method overrides CreatureAI method.<br>
     * <b>What it does:</b><br>
     * Check if actual intention is set to CAST and, if so, retrieves latest intention before the actual CAST and set it as the current intention for the player.
     */
    @Override
    public void notifyActionFinishCasting() {
        if (getIntention() == Intention.CAST) {
            // Run interrupted or next intention.
            if (nextIntention != null) {
                if (nextIntention != Intention.CAST) {
                    replaySavedIntention();
                } else {
                    clearSavedIntention();
                    setIntentionIdle();
                }
            } else {
                // Set intention to idle if skill doesn't change intention.
                setIntentionIdle();
            }
        }

        super.notifyActionFinishCasting();
    }

    @Override
    public void setIntentionRest() {
        if (getIntention() == Intention.REST) {
            return;
        }

        clearSavedIntention();
        intention = Intention.REST;
        setTarget(null);
        if (getAttackTarget() != null) {
            setAttackTarget(null);
        }

        clientStopMoving(null);
    }

    @Override
    public void setIntentionActive() {
        setIntentionIdle();
    }

    /**
     * Manage the Move To Intention : Stop current Attack and Launch a Move to Location Task.<br>
     * <br>
     * <b><u>Actions</u> : </b>
     * <ul>
     * <li>Stop the actor auto-attack server side AND client side by sending Server->Client packet AutoAttackStop (broadcast)</li>
     * <li>Set the Intention of this AI to MOVE_TO</li>
     * <li>Move the actor to Location (x,y,z) server side AND client side by sending Server->Client packet MoveToLocation (broadcast)</li>
     * </ul>
     */
    @Override
    public void setIntentionMoveTo(ILocational loc) {
        if (getIntention() == Intention.REST) {
            // Cancel action client side by sending Server->Client packet ActionFailed to the Player actor.
            clientActionFailed();
            return;
        }

        final Player player = actor.controller();
        if (Duels.isDefeated(player)) {
            clientActionFailed();
            player.tell(MessageKey.YOU_CANNOT_MOVE_WHILE_FROZEN_PLEASE_WAIT);
            return;
        }

        if (actor.isAllSkillsDisabled() || actor.isCastingNow() || actor.isAttackingNow()) {
            clientActionFailed();
            // Save the move-to as the next intention to replay once ready.
            nextIntention = Intention.MOVE_TO;
            savedMoveTo = loc;
            return;
        }

        stopFollow();

        // Set the Intention of this AbstractAI to MOVE_TO.
        clearSavedIntention();
        intention = Intention.MOVE_TO;

        // Stop the actor auto-attack client side by sending Server->Client packet AutoAttackStop (broadcast).
        clientStopAutoAttack();

        // Abort the attack of the Creature and send Server->Client ActionFailed packet.
        actor.abortAttack();

        // Move the actor to Location (x,y,z) server side AND client side by sending Server->Client packet
        // MoveToLocation (broadcast).
        moveTo(loc.getX(), loc.getY(), loc.getZ());
    }

    @Override
    public void setIntentionCast(Skill skill, WorldObject target) {
        // Forget next if it's not cast or it's cast and skill is toggle.
        if ((skill == null) || !skill.isToggle()) {
            // New non-toggle cast: clear any stale saved intention and remember the current one if it differs.
            if (intention != Intention.CAST) {
                saveCurrentIntentionForCast();
            }
        }

        super.setIntentionCast(skill, target);
    }

    /** It walks to the target of a skill, or the skill has not begun for another reason. */
    public boolean isAboutToCast() {
        return (getIntention() == Intention.CAST) && !castBegun;
    }

    @Override
    protected void changeIntentionToCast(Skill skill, WorldObject target) {
        castBegun = false;
        super.changeIntentionToCast(skill, target);
    }

    @Override
    protected void clientNotifyDead() {
        clientMovingToPawnOffset = 0;
        super.clientNotifyDead();
    }

    private void thinkAttack() {
        final Damageable target = getAttackTarget();
        if (target == null) {
            return;
        }

        if (checkTargetLostOrDead(target)) {
            // Notify the target
            setAttackTarget(null);
            return;
        }

        if (maybeMoveToPawn(target, actor.getPhysicalAttackRange())) {
            return;
        }

        clientStopMoving(null);
        actor.doAttack(target);
    }

    private void thinkCast() {
        // The end of a cast is told a moment later; until then the end of a swing would begin it again.
        if (castBegun) {
            return;
        }

        final WorldObject target = getCastTarget();
        if ((skill.getTargetType() == TargetType.GROUND) && (actor instanceof Player player)) {
            if (maybeMoveToPosition(PressedSkills.point(player), actor.getMagicalAttackRange(skill))) {
                return;
            }
        } else {
            if (checkTargetLost(target)) {
                if (skill.hasNegativeEffect() && (getAttackTarget() != null)) {
                    // Notify the target
                    setCastTarget(null);
                }

                return;
            }

            if ((target != null) && maybeMoveToPawn(target, actor.getMagicalAttackRange(skill))) {
                return;
            }
        }

        if ((skill.getHitTime() > 50) && !skill.isSimultaneousCast()) {
            clientStopMoving(null);
        }

        castBegun = true;
        // Check if target has changed. A skill on oneself may ask whom the player has selected, as those of Santa's hat
        // do.
        final WorldObject currentTarget = actor.getTarget();
        if ((currentTarget != target)
                && (currentTarget != null)
                && (target != null)
                && (skill.getTargetType() != TargetType.SELF)) {
            actor.setTarget(target);
            actor.doCast(skill);
            actor.setTarget(currentTarget);
            return;
        }

        actor.doCast(skill);
    }

    private void thinkPickUp() {
        if (actor.isAllSkillsDisabled() || actor.isCastingNow()) {
            return;
        }

        final WorldObject target = getTarget();
        if (checkTargetLost(target) || maybeMoveToPawn(target, 36)) {
            return;
        }

        setIntentionIdle();
        if (target instanceof GroundItem ground) {
            GroundItems.take(actor.controller(), ground);
        }
    }

    private void thinkInteract() {
        if (actor.isAllSkillsDisabled() || actor.isCastingNow()) {
            return;
        }

        final WorldObject target = getTarget();
        if (checkTargetLost(target) || maybeMoveToPawn(target, 36)) {
            return;
        }

        if (target instanceof Damageable near) {
            actor.controller().doInteract(near);
        }

        setIntentionIdle();
    }

    @Override
    public void notifyActionThink() {
        if (thinking && (getIntention() != Intention.CAST)) {
            return;
        }

        thinking = true;
        try {
            if (getIntention() == Intention.ATTACK) {
                thinkAttack();
            } else if (getIntention() == Intention.CAST) {
                thinkCast();
            } else if (getIntention() == Intention.PICK_UP) {
                thinkPickUp();
            } else if (getIntention() == Intention.INTERACT) {
                thinkInteract();
            }
        } finally {
            thinking = false;
        }
    }
}
