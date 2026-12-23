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
package app.l2nx.highfive.mechanics.skill;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.actor.stat.StatChanges;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.mechanics.stats.Formulas;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.skill.view.EffectIcon;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import java.util.List;

/**
 * Buff Info.<br>
 * Complex DTO that holds all the information for a given buff (or debuff or dance/song) set of effects issued by an skill.
 * @author Zoey76, Mobius
 */
@SingleWriter
public class BuffInfo {
    private final Creature effector;

    private final Creature effected;

    private final Skill skill;

    // Filled before the buff joins an effect list and never changed after, so its own walks need no copy.
    private final ObjectArrayList<AbstractEffect> effects = new ObjectArrayList<>(1);

    private final EffectTiming timing;

    private final BuffTimer timer = new BuffTimer(this);

    private SkillFinishType finishType = SkillFinishType.NORMAL;

    private boolean inUse = true;

    private boolean started;

    private boolean finished;

    private final boolean landed;

    public BuffInfo(Creature effector, Creature effected, Skill skill) {
        this(effector, effected, skill, false);
    }

    /** @param landed the skill had hit before, and the turn of this target has come only now */
    BuffInfo(Creature effector, Creature effected, Skill skill, boolean landed) {
        this.landed = landed;
        this.effector = effector;
        this.effected = effected;
        this.skill = skill;
        timing = new EffectTiming(Formulas.calcEffectAbnormalTime(effector, effected, skill), gameNow());
    }

    /** One that has died does no damage any more, except by a hit that had landed while it lived. */
    public boolean mayDamage() {
        WorldPartition.assertOwner();
        return landed || !effector.isAlikeDead();
    }

    public Creature getEffector() {
        WorldPartition.assertOwner();
        return effector;
    }

    public Creature getEffected() {
        WorldPartition.assertOwner();
        return effected;
    }

    public Skill getSkill() {
        WorldPartition.assertOwner();
        return skill;
    }

    public List<AbstractEffect> getEffects() {
        WorldPartition.assertOwner();
        return ObjectLists.unmodifiable(effects);
    }

    public boolean hasEffectType(EffectType type) {
        WorldPartition.assertOwner();
        for (int i = 0, size = effects.size(); i < size; i++) {
            if (effects.get(i).getEffectType() == type) {
                return true;
            }
        }

        return false;
    }

    public int getEffectFlags() {
        WorldPartition.assertOwner();
        int flags = 0;
        for (int i = 0, size = effects.size(); i < size; i++) {
            flags |= effects.get(i).getEffectFlags();
        }

        return flags;
    }

    public void setFinishType(SkillFinishType finishType) {
        WorldPartition.assertOwner();
        this.finishType = finishType;
    }

    public boolean isInUse() {
        WorldPartition.assertOwner();
        return inUse;
    }

    public void setInUse(boolean inUse) {
        WorldPartition.assertOwner();
        this.inUse = inUse;
    }

    public int getAbnormalTime() {
        WorldPartition.assertOwner();
        return timing.abnormalTime();
    }

    public void setAbnormalTime(int abnormalTime) {
        WorldPartition.assertOwner();
        timing.setAbnormalTime(abnormalTime);
        if (started) {
            timer.endAt(timing.endsAt());
        }
    }

    /** Lasts its whole time again from now on. Nothing else changes, so the player is not told that it ended and came back. */
    public void renew() {
        WorldPartition.assertOwner();
        timing.restart(gameNow());
        timer.endAt(timing.endsAt());
        effected.getEffectList().updateEffectIcons(false);
    }

    private static long gameNow() {
        return WorldPartition.loop().gameNow();
    }

    public void addEffect(AbstractEffect effect) {
        WorldPartition.assertOwner();
        effects.add(effect);
    }

    public int getTime() {
        WorldPartition.assertOwner();
        return timing.remainingSeconds(gameNow());
    }

    /** {@code null} when the effect has already run out and is waiting for removal. */
    public StoredEffect toStoredEffect(long now) {
        WorldPartition.assertOwner();
        return timing.toStored(now);
    }

    /** Must be called before the buff is added to the effect list, which schedules its ticks. */
    public void restoreTiming(StoredEffect stored) {
        WorldPartition.assertOwner();
        timing.restore(stored, gameNow());
    }

    public boolean isRemoved() {
        WorldPartition.assertOwner();
        return finishType == SkillFinishType.REMOVED;
    }

    public boolean isFinished() {
        WorldPartition.assertOwner();
        return finished;
    }

    /**
     * Does not remove the buff info from the effect list; call
     * {@link EffectList#stopSkillEffects(SkillFinishType, Skill)} for that.
     */
    public void stopAllEffects(SkillFinishType type, boolean broadcast) {
        WorldPartition.assertOwner();
        finishType = type;
        finishEffects(broadcast);
    }

    public void initializeEffects() {
        WorldPartition.assertOwner();
        if ((effected == null) || (skill == null)) {
            return;
        }

        if ((effected instanceof Player player)
                && (player.hasEnteredWorld() || PlayerConfig.SHOW_EFFECT_MESSAGES_ON_LOGIN)
                && !skill.isPassive()) {
            final MessageShownBuilder sm = MessageShown.builder(MessageKey.S1_S_EFFECT_CAN_BE_FELT);
            sm.skill(skill.getId(), skill.getLevel());
            effected.tell(sm.build());
        }

        // Before the starts: a start that throws must not leave a buff without an end.
        started = true;
        if (effected.getEffectList().areTimersStopped()) {
            timer.stop();
        }
        timer.endAt(timing.endsAt());

        boolean update = false;
        for (int i = 0, size = effects.size(); i < size; i++) {
            final AbstractEffect effect = effects.get(i);
            if (effect.isInstant() || (effected.isDead() && !skill.isPassive())) {
                continue;
            }

            effect.onStart(effector, effected, skill);

            // A start that stopped this buff already cleared its timer and stats; anything added now would never be
            // removed.
            if (finished) {
                return;
            }

            // Target died from the initial effect: a continuous effect would tick forever.
            if (effected.isDead() && !skill.isPassive()) {
                continue;
            }

            if (effect.getTicks() > 0) {
                final long now = gameNow();
                final long tickPeriod = (long) effect.getTicks() * PlayerConfig.EFFECT_TICK_RATIO;
                timer.tick(effect, now + timing.firstTickDelay(now, tickPeriod), tickPeriod);
            }

            StatChanges.put(effected, effect, effect.modifiers(effector, effected, skill));

            update = true;
        }

        if (update) {
            if (effected.isSummon()) {
                effected.asSummon().updateAndBroadcastStatus();
            }

            addAbnormalVisualEffects();
        }
    }

    public void onTick(AbstractEffect effect) {
        WorldPartition.assertOwner();
        boolean continueForever = false;

        if (inUse) {
            continueForever = effect.onActionTime(effector, effected, skill);
        }

        if (!continueForever && skill.isToggle()) {
            effected.getEffectList().stopSkillEffects(SkillFinishType.REMOVED, skill);
        }
    }

    public EffectIcon icon() {
        WorldPartition.assertOwner();
        return new EffectIcon(
                skill.getDisplayId(), skill.getDisplayLevel(), timing.abnormalTime() > 0 ? getTime() : null);
    }

    void expire() {
        effected.getEffectList().remove(SkillFinishType.NORMAL, this);
    }

    public void finishEffects(boolean broadcast) {
        WorldPartition.assertOwner();
        finished = true;
        timer.stop();
        removeStatsOfEffects();

        for (int i = 0, size = effects.size(); i < size; i++) {
            final AbstractEffect effect = effects.get(i);
            if (!effect.isInstant()) {
                effect.onExit(effector, effected, skill);
            }
        }

        removeAbnormalVisualEffects(broadcast);

        if (!(effected.isSummon() && !effected.asSummon().getOwner().hasSummon())) {
            MessageKey smId = null;
            if (finishType == SkillFinishType.SILENT) {
            } else if (skill.isToggle()) {
                smId = MessageKey.S1_HAS_BEEN_ABORTED;
            } else if (finishType == SkillFinishType.REMOVED) {
                smId = MessageKey.THE_EFFECT_OF_S1_HAS_BEEN_REMOVED;
            } else if (!skill.isPassive()) {
                smId = MessageKey.S1_HAS_WORN_OFF;
            }

            if (smId != null) {
                final MessageShownBuilder sm = MessageShown.builder(smId);
                sm.skill(skill.getId(), skill.getLevel());
                effected.tell(sm.build());
            }
        }

        if (this == effected.getEffectList().getShortBuff()) {
            effected.getEffectList().shortBuffStatusUpdate(null);
        }
    }

    /**
     * Stops the ticks and the end without exiting the effects: a replaced passive must not run its exit, which may
     * clamp HP. The duration keeps counting down.
     */
    public void stopTimer() {
        WorldPartition.assertOwner();
        timer.stop();
    }

    public void resumeTimer() {
        WorldPartition.assertOwner();
        timer.resume(gameNow());
    }

    public boolean isAbnormalType(AbnormalType type) {
        WorldPartition.assertOwner();
        return skill.getAbnormalType() == type;
    }

    private void addAbnormalVisualEffects() {
        if (skill.hasAbnormalVisualEffects()) {
            effected.startAbnormalVisualEffect(false, skill.getAbnormalVisualEffects());
        }

        if (effected.isPlayer() && skill.hasAbnormalVisualEffectsEvent()) {
            effected.startAbnormalVisualEffect(false, skill.getAbnormalVisualEffectsEvent());
        }

        if (skill.hasAbnormalVisualEffectsSpecial()) {
            effected.startAbnormalVisualEffect(false, skill.getAbnormalVisualEffectsSpecial());
        }

        if (isVisible()) {
            effected.updateAbnormalEffect();
        }
    }

    // Most buffs change nothing others see, and an appearance goes to every viewer.
    private boolean isVisible() {
        return skill.hasAbnormalVisualEffects()
                || skill.hasAbnormalVisualEffectsSpecial()
                || (effected.isPlayer() && skill.hasAbnormalVisualEffectsEvent());
    }

    private void removeAbnormalVisualEffects(boolean broadcast) {
        if ((effected == null) || (skill == null)) {
            return;
        }

        if (skill.hasAbnormalVisualEffects()) {
            effected.stopAbnormalVisualEffect(false, skill.getAbnormalVisualEffects());
        }

        if (effected.isPlayer() && skill.hasAbnormalVisualEffectsEvent()) {
            effected.stopAbnormalVisualEffect(false, skill.getAbnormalVisualEffectsEvent());
        }

        if (skill.hasAbnormalVisualEffectsSpecial()) {
            effected.stopAbnormalVisualEffect(false, skill.getAbnormalVisualEffectsSpecial());
        }

        if (broadcast && isVisible()) {
            effected.updateAbnormalEffect();
        }
    }

    public void addStats() {
        WorldPartition.assertOwner();
        for (int i = 0, size = effects.size(); i < size; i++) {
            StatChanges.put(effected, effects.get(i), effects.get(i).modifiers(effector, effected, skill));
        }
    }

    public void removeStats() {
        WorldPartition.assertOwner();
        removeStatsOfEffects();
    }

    private void removeStatsOfEffects() {
        for (int i = 0, size = effects.size(); i < size; i++) {
            StatChanges.remove(effected, effects.get(i));
        }
    }

    @Override
    public String toString() {
        return "BuffInfo [effector=" + effector + ", effected=" + effected + ", skill=" + skill + ", effects=" + effects
                + ", abnormalTime=" + timing.abnormalTime() + ", isRemoved="
                + (finishType == SkillFinishType.REMOVED) + ", isInUse=" + inUse + "]";
    }
}
