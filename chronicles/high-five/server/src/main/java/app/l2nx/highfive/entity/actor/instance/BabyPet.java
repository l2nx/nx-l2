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
package app.l2nx.highfive.entity.actor.instance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.data.holders.PetData;
import app.l2nx.highfive.data.holders.PetData.PetSkillLearn;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

@SingleWriter
public class BabyPet extends Pet {
    private static final int BUFF_CONTROL = 5771;
    private static final int AWAKENING = 5753;

    protected List<SkillHolder> buffs = null;
    protected SkillHolder majorHeal = null;
    protected SkillHolder minorHeal = null;
    protected SkillHolder recharge = null;

    private int levelOfSkills;

    private ScheduledFuture<?> castTask;

    protected boolean inSupportMode = true;

    public BabyPet(NpcTemplate template, Player owner, Item control) {
        super(template, owner, control);
        setInstanceType(InstanceType.BabyPet);
    }

    public BabyPet(NpcTemplate template, Player owner, Item control, byte level) {
        super(template, owner, control, level);
        setInstanceType(InstanceType.BabyPet);
    }

    public boolean isInSupportMode() {
        WorldPartition.assertOwner();
        return inSupportMode;
    }

    @Override
    public void onSpawn() {
        WorldPartition.assertOwner();
        super.onSpawn();

        learnSkills();
        startCastTask();
    }

    private void learnSkills() {
        buffs = null;
        majorHeal = null;
        minorHeal = null;
        recharge = null;
        levelOfSkills = getLevel();

        final PetData data = PetDataTable.getInstance().getPetData(getId());
        for (PetSkillLearn learned : data.getAvailableSkills()) {
            final int id = learned.getSkillId();
            final int level = data.getAvailableLevel(id, levelOfSkills);
            if ((level == 0) || (id == BUFF_CONTROL) || (id == AWAKENING)) {
                continue;
            }

            final Skill skill = SkillData.getInstance().getSkill(id, level);
            if (skill != null) {
                learn(skill);
            }
        }
    }

    private void learn(Skill skill) {
        if (skill.hasEffectType(EffectType.MANAHEAL_BY_LEVEL)) {
            recharge = new SkillHolder(skill);
        } else if (skill.hasEffectType(EffectType.HEAL)) {
            learnHeal(new SkillHolder(skill));
        } else if (isCastByItself(skill)) {
            if (buffs == null) {
                buffs = new ArrayList<>();
            }

            buffs.add(new SkillHolder(skill));
        }
    }

    private void learnHeal(SkillHolder heal) {
        if (majorHeal == null) {
            majorHeal = heal;
            minorHeal = heal;
        } else if (heal.getSkill().getPower() > minorHeal.getSkill().getPower()) {
            majorHeal = heal;
        } else {
            minorHeal = heal;
        }
    }

    // Only the owner is looked at for what is missing: a buff of the pet itself would be cast without end. That and one
    // that costs an item wait for an order.
    static boolean isCastByItself(Skill skill) {
        return skill.isContinuous()
                && !skill.isDebuff()
                && skill.getTargetType() != TargetType.SELF
                && skill.getItemConsumeId() == 0;
    }

    @Override
    protected boolean die(Creature killer) {
        WorldPartition.assertOwner();
        if (!super.die(killer)) {
            return false;
        }

        stopCastTask();
        abortCast();
        return true;
    }

    @Override
    public void unSummon(Player owner) {
        WorldPartition.assertOwner();
        stopCastTask();
        abortCast();
        super.unSummon(owner);
    }

    @Override
    public void doRevive() {
        WorldPartition.assertOwner();
        super.doRevive();
        startCastTask();
    }

    @Override
    public void onDecay() {
        WorldPartition.assertOwner();
        super.onDecay();

        if (buffs != null) {
            buffs.clear();
        }
    }

    void startCastTask() {
        // A teleport spawns the pet again.
        stopCastTask();
        if (!isDead() && ((majorHeal != null) || (buffs != null) || (recharge != null))) {
            castTask = WorldPartition.loop().scheduleAtFixedRate(new CastTask(this), 3000, 2000, TimeUnit.MILLISECONDS);
        }
    }

    @Override
    public void switchMode() {
        WorldPartition.assertOwner();
        inSupportMode = !inSupportMode;
    }

    private void stopCastTask() {
        if (castTask != null) {
            castTask.cancel(false);
            castTask = null;
        }
    }

    private boolean hasMpFor(Skill skill) {
        return getCurrentMp() >= (getStat().getMpConsume(skill) + getStat().getMpInitialConsume(skill));
    }

    protected void castSkill(Skill skill) {
        // A cast cancels follow/move; snapshot the follow status to restore it below.
        final boolean previousFollowStatus = getFollowStatus();

        if (!previousFollowStatus && !isInsideRadius3D(getOwner(), skill.getCastRange())) {
            return;
        }

        setTarget(getOwner());
        if (useMagic(skill, false, false)) {
            final MessageShownBuilder msg = MessageShown.builder(MessageKey.YOUR_PET_USES_S1);
            msg.skill(skill.getId(), skill.getLevel());
            tell(msg.build());
        }

        // useMagic flips the follow status only if the cast really starts; revert it, or the
        // timer tick would abort an attack the pet was ordered to make.
        if (previousFollowStatus != getFollowStatus()) {
            setFollowStatus(previousFollowStatus);
        }
    }

    private class CastTask implements Runnable {
        private final BabyPet baby;
        private final List<Skill> currentBuffs = new ArrayList<>();

        public CastTask(BabyPet baby) {
            this.baby = baby;
        }

        @Override
        public void run() {
            final Player owner = baby.getOwner();

            if ((owner == null) || owner.isDead() || owner.isInvul()) {
                return;
            }

            if (baby.isDead()
                    || baby.isCastingNow()
                    || baby.isBetrayed()
                    || baby.isMuted()
                    || baby.isOutOfControl()
                    || !inSupportMode
                    || (baby.getAI().getIntention() == Intention.CAST)) {
                return;
            }

            if (baby.getLevel() != baby.levelOfSkills) {
                baby.learnSkills();
            }

            Skill skill = null;
            if (majorHeal != null) {
                final double hpPercent = owner.getCurrentHp() / owner.getMaxHp();
                final boolean isImprovedBaby = isInCategory(CategoryType.BABY_PET_GROUP);
                if ((isImprovedBaby && (hpPercent < 0.3)) || (!isImprovedBaby && (hpPercent < 0.15))) {
                    skill = majorHeal.getSkill();
                    if (!baby.isSkillDisabled(skill)
                            && (ClockBridge.random().nextInt(100) <= 75)
                            && baby.hasMpFor(skill)) {
                        castSkill(skill);
                        return;
                    }
                } else if ((majorHeal.getSkill() != minorHeal.getSkill())
                        && ((isImprovedBaby && (hpPercent < 0.7)) || (!isImprovedBaby && (hpPercent < 0.8)))) {
                    skill = minorHeal.getSkill();
                    if (!baby.isSkillDisabled(skill)
                            && (ClockBridge.random().nextInt(100) <= 25)
                            && baby.hasMpFor(skill)) {
                        castSkill(skill);
                        return;
                    }
                }
            }

            if (!baby.isAffectedBySkill(BUFF_CONTROL)) {
                if ((buffs != null) && !buffs.isEmpty()) {
                    for (SkillHolder buff : buffs) {
                        skill = buff.getSkill();
                        if (baby.isSkillDisabled(skill)) {
                            continue;
                        }

                        if (!baby.hasMpFor(skill)) {
                            continue;
                        }

                        final BuffInfo buffInfo =
                                owner.getEffectList().getBuffInfoByAbnormalType(skill.getAbnormalType());
                        if ((buffInfo != null)
                                && (skill.getAbnormalLevel()
                                        <= buffInfo.getSkill().getAbnormalLevel())) {
                            continue;
                        }

                        if (owner.getEffectList().isBlockedAbnormalType(skill.getAbnormalType())) {
                            continue;
                        }

                        currentBuffs.add(skill);
                    }
                }

                if (!currentBuffs.isEmpty()) {
                    skill = currentBuffs.get(ClockBridge.random().nextInt(currentBuffs.size()));
                    castSkill(skill);
                    currentBuffs.clear();
                    return;
                }
            }

            if ((recharge != null)
                    && owner.isInCombat()
                    && ((owner.getCurrentMp() / owner.getMaxMp()) < 0.6)
                    && (ClockBridge.random().nextInt(100) <= 60)) {
                skill = recharge.getSkill();
                if (!baby.isSkillDisabled(skill) && baby.hasMpFor(skill)) {
                    castSkill(skill);
                }
            }
        }
    }
}
