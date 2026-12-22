/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.entity.actor.instance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.sql.CharSummonTable;
import app.l2nx.highfive.data.sql.SummonEffectTable;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.StoredEffect;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SetSummonRemainTime;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.Map.Entry;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * @author UnAfraid
 */
@SingleWriter
public class Servitor extends Summon implements Runnable {

    private float expMultiplier = 0;

    private ItemHolder itemConsume;

    private int lifeTime;

    private int lifeTimeRemaining;

    private int itemConsumeInterval;

    private int consumeItemIntervalRemaining;
    protected ScheduledFuture<?> summonLifeTask;

    private int referenceSkill;

    public Servitor(NpcTemplate template, Player owner) {
        super(template, owner);
        setInstanceType(InstanceType.Servitor);
        setShowSummonAnimation(true);
    }

    public float getExpMultiplier() {
        WorldPartition.assertOwner();
        return expMultiplier;
    }

    public void setExpMultiplier(float expMultiplier) {
        WorldPartition.assertOwner();
        this.expMultiplier = expMultiplier;
    }

    public ItemHolder getItemConsume() {
        WorldPartition.assertOwner();
        return itemConsume;
    }

    public void setItemConsume(ItemHolder itemConsume) {
        WorldPartition.assertOwner();
        this.itemConsume = itemConsume;
    }

    public int getLifeTime() {
        WorldPartition.assertOwner();
        return lifeTime;
    }

    public int getLifeTimeRemaining() {
        WorldPartition.assertOwner();
        return lifeTimeRemaining;
    }

    public void setLifeTimeRemaining(int lifeTimeRemaining) {
        WorldPartition.assertOwner();
        this.lifeTimeRemaining = lifeTimeRemaining;
    }

    public int getItemConsumeInterval() {
        WorldPartition.assertOwner();
        return itemConsumeInterval;
    }

    public int getReferenceSkill() {
        WorldPartition.assertOwner();
        return referenceSkill;
    }

    public void setReferenceSkill(int referenceSkill) {
        WorldPartition.assertOwner();
        this.referenceSkill = referenceSkill;
    }

    @Override
    public void onSpawn() {
        WorldPartition.assertOwner();
        super.onSpawn();
        if (summonLifeTask == null) {
            summonLifeTask = WorldPartition.loop().scheduleAtFixedRate(this, 0, 5000, TimeUnit.MILLISECONDS);
        }
    }

    @Override
    public int getLevel() {
        WorldPartition.assertOwner();
        final NpcTemplate template = getTemplate();
        return (template != null) ? template.getLevel() : 0;
    }

    @Override
    public int getSummonType() {
        WorldPartition.assertOwner();
        return 1;
    }

    public void setItemConsumeInterval(int interval) {
        WorldPartition.assertOwner();
        itemConsumeInterval = interval;
        consumeItemIntervalRemaining = interval;
    }

    public void setLifeTime(int lifeTime) {
        WorldPartition.assertOwner();
        this.lifeTime = lifeTime;
        lifeTimeRemaining = lifeTime;
    }

    @Override
    protected boolean die(Creature killer) {
        WorldPartition.assertOwner();
        if (!super.die(killer)) {
            return false;
        }

        if (summonLifeTask != null) {
            summonLifeTask.cancel(false);
        }

        CharSummonTable.getInstance().removeServitor(getOwner());
        return true;
    }

    @Override
    public void doPickupItem(WorldObject object) {
        WorldPartition.assertOwner();
    }

    @Override
    public void setRestoreSummon(boolean value) {
        WorldPartition.assertOwner();
        restoreSummon = value;
    }

    @Override
    public void stopSkillEffects(SkillFinishType type, int skillId) {
        WorldPartition.assertOwner();
        super.stopSkillEffects(type, skillId);
        SummonEffectTable.getInstance().removeServitorEffects(getOwner(), getReferenceSkill(), skillId);
    }

    @Override
    public void storeMe() {
        WorldPartition.assertOwner();
        if ((referenceSkill == 0) || isDead()) {
            return;
        }

        if (PlayerConfig.RESTORE_SERVITOR_ON_RECONNECT) {
            CharSummonTable.getInstance().saveSummon(this);
        }
    }

    @Override
    public void storeEffect(boolean storeEffects) {
        WorldPartition.assertOwner();
        if (!PlayerConfig.SUMMON_STORE_SKILL_COOLTIME
                || (getOwner() == null)
                || getOwner().isInOlympiadMode()) {
            return;
        }

        SummonEffectTable.getInstance().clearServitorEffects(getOwner(), getReferenceSkill());
        if (storeEffects) {
            for (Entry<Skill, StoredEffect> entry :
                    effectsToStore(ClockBridge.gameMillis()).entrySet()) {
                SummonEffectTable.getInstance()
                        .addServitorEffect(getOwner(), getReferenceSkill(), entry.getKey(), entry.getValue());
            }
        }
    }

    @Override
    public void restoreEffects() {
        WorldPartition.assertOwner();
        if (getOwner().isInOlympiadMode()) {
            return;
        }

        SummonEffectTable.getInstance().applyServitorEffects(this, getOwner(), getReferenceSkill());
    }

    @Override
    public void unSummon(Player owner) {
        WorldPartition.assertOwner();
        if (summonLifeTask != null) {
            summonLifeTask.cancel(false);
        }

        try {
            super.unSummon(owner);
        } finally {
            if (!restoreSummon) {
                CharSummonTable.getInstance().removeServitor(owner);
            }
        }
    }

    @Override
    public boolean destroyItem(
            ItemProcessType process, int objectId, long count, WorldObject reference, boolean sendMessage) {
        WorldPartition.assertOwner();
        return getOwner().destroyItem(process, objectId, count, reference, sendMessage);
    }

    @Override
    public boolean destroyItemByItemId(
            ItemProcessType process, int itemId, long count, WorldObject reference, boolean sendMessage) {
        WorldPartition.assertOwner();
        return getOwner().destroyItemByItemId(process, itemId, count, reference, sendMessage);
    }

    @Override
    public byte getAttackElement() {
        WorldPartition.assertOwner();
        return getOwner() != null ? getOwner().getAttackElement() : super.getAttackElement();
    }

    @Override
    public int getAttackElementValue(byte attackAttribute) {
        WorldPartition.assertOwner();
        return getOwner() != null
                ? getOwner().getAttackElementValue(attackAttribute)
                : super.getAttackElementValue(attackAttribute);
    }

    @Override
    public int getDefenseElementValue(byte defenseAttribute) {
        WorldPartition.assertOwner();
        return getOwner() != null
                ? getOwner().getDefenseElementValue(defenseAttribute)
                : super.getDefenseElementValue(defenseAttribute);
    }

    @Override
    public boolean isServitor() {
        WorldPartition.assertOwner();
        return true;
    }

    @Override
    public Servitor asServitor() {
        WorldPartition.assertOwner();
        return this;
    }

    @Override
    public void run() {
        WorldPartition.assertOwner();
        final int usedtime = 5000;
        lifeTimeRemaining -= usedtime;
        if (isDead() || !isSpawned()) {
            if (summonLifeTask != null) {
                summonLifeTask.cancel(false);
            }
            return;
        }

        if (lifeTimeRemaining < 0) {
            tell(MessageKey.YOUR_SERVITOR_PASSED_AWAY);
            unSummon(getOwner());
            return;
        }

        if (itemConsumeInterval > 0) {
            consumeItemIntervalRemaining -= usedtime;

            if ((consumeItemIntervalRemaining <= 0)
                    && (itemConsume.getCount() > 0)
                    && (itemConsume.getId() > 0)
                    && !isDead()) {
                if (destroyItemByItemId(null, itemConsume.getId(), itemConsume.getCount(), this, false)) {
                    final MessageShownBuilder msg = MessageShown.builder(MessageKey.A_SUMMONED_MONSTER_USES_S1);
                    msg.item(itemConsume.getId());
                    tell(msg.build());

                    consumeItemIntervalRemaining = itemConsumeInterval;
                } else {
                    tell(
                            MessageKey
                                    .SINCE_YOU_DO_NOT_HAVE_ENOUGH_ITEMS_TO_MAINTAIN_THE_SERVITOR_S_STAY_THE_SERVITOR_HAS_DISAPPEARED);
                    unSummon(getOwner());
                }
            }
        }

        sendPacket(new SetSummonRemainTime(lifeTime, lifeTimeRemaining));
        updateEffectIcons();
    }

    @Override
    public double getMAtk(Creature target, Skill skill) {
        WorldPartition.assertOwner();
        final Player player = controller();
        if (player == null) {
            return super.getMAtk(target, skill);
        }

        return super.getMAtk(target, skill)
                + (player.getMAtk(target, skill) * (player.getServitorShareBonus(Stat.MAGIC_ATTACK) - 1.0));
    }

    @Override
    public double getMDef(Creature target, Skill skill) {
        WorldPartition.assertOwner();
        final Player player = controller();
        if (player == null) {
            return super.getMDef(target, skill);
        }

        return super.getMDef(target, skill)
                + (player.getMDef(target, skill) * (player.getServitorShareBonus(Stat.MAGIC_DEFENCE) - 1.0));
    }

    @Override
    public double getPAtk(Creature target) {
        WorldPartition.assertOwner();
        final Player player = controller();
        if (player == null) {
            return super.getPAtk(target);
        }

        return super.getPAtk(target)
                + (player.getPAtk(target) * (player.getServitorShareBonus(Stat.POWER_ATTACK) - 1.0));
    }

    @Override
    public double getPDef(Creature target) {
        WorldPartition.assertOwner();
        final Player player = controller();
        if (player == null) {
            return super.getPDef(target);
        }

        return super.getPDef(target)
                + (player.getPDef(target) * (player.getServitorShareBonus(Stat.POWER_DEFENCE) - 1.0));
    }

    @Override
    public int getMAtkSpd() {
        WorldPartition.assertOwner();
        final Player player = controller();
        if (player == null) {
            return super.getMAtkSpd();
        }

        return (int) (super.getMAtkSpd()
                + (player.getMAtkSpd() * (player.getServitorShareBonus(Stat.MAGIC_ATTACK_SPEED) - 1.0)));
    }

    @Override
    public int getMaxHp() {
        WorldPartition.assertOwner();
        final Player player = controller();
        if (player == null) {
            return super.getMaxHp();
        }

        return (int) (super.getMaxHp() + (player.getMaxHp() * (player.getServitorShareBonus(Stat.MAX_HP) - 1.0)));
    }

    @Override
    public int getMaxMp() {
        WorldPartition.assertOwner();
        final Player player = controller();
        if (player == null) {
            return super.getMaxMp();
        }

        return (int) (super.getMaxMp() + (player.getMaxMp() * (player.getServitorShareBonus(Stat.MAX_MP) - 1.0)));
    }

    @Override
    public int getCriticalHit(Creature target, Skill skill) {
        WorldPartition.assertOwner();
        final Player player = controller();
        if (player == null) {
            return super.getCriticalHit(target, skill);
        }

        return (int) (super.getCriticalHit(target, skill)
                + ((player.getCriticalHit(target, skill)) * (player.getServitorShareBonus(Stat.CRITICAL_RATE) - 1.0)));
    }

    @Override
    public double getPAtkSpd() {
        WorldPartition.assertOwner();
        final Player player = controller();
        if (player == null) {
            return super.getPAtkSpd();
        }

        return super.getPAtkSpd()
                + (player.getPAtkSpd() * (player.getServitorShareBonus(Stat.POWER_ATTACK_SPEED) - 1.0));
    }
}
