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
package app.l2nx.highfive.scripts.handlers.skill.effects;

import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.custom.ClassBalanceConfig;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.item.enums.ShotType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.CrystalType;
import app.l2nx.highfive.mechanics.conditions.Condition;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.Formulas;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.util.StatSet;

/**
 * Heal effect implementation.
 * @author UnAfraid
 */
public class Heal extends AbstractEffect {
    private final double power;

    public Heal(Condition attachCond, Condition applyCond, StatSet set, StatSet params) {
        super(attachCond, applyCond, set, params);

        power = params.getDouble("power", 0);
    }

    @Override
    public EffectType getEffectType() {
        return EffectType.HEAL;
    }

    @Override
    public boolean isInstant() {
        return true;
    }

    @Override
    public void onStart(Creature effector, Creature effected, Skill skill) {
        if ((effected == null) || effected.isDead() || effected.isDoor() || effected.isInvul()) {
            return;
        }

        double amount = power;
        double staticShotBonus = 0;
        int mAtkMul = 1;
        final boolean sps = skill.isMagic() && effector.isChargedShot(ShotType.SPIRITSHOTS);
        final boolean bss = skill.isMagic() && effector.isChargedShot(ShotType.BLESSED_SPIRITSHOTS);
        if (((sps || bss) && (effector.isPlayer() && effector.asPlayer().isMageClass())) || effector.isSummon()) {
            staticShotBonus = skill.getMpConsume(); // static bonus for spiritshots
            mAtkMul = bss ? 4 : 2;
            staticShotBonus *= bss ? 2.4 : 1.0;
        } else if ((sps || bss) && effector.isNpc()) {
            staticShotBonus = 2.4 * skill.getMpConsume(); // always blessed spiritshots
            mAtkMul = 4;
        } else {
            // no static bonus
            // grade dynamic bonus
            final Item weaponInst = effector.getActiveWeaponInstance();
            if (weaponInst != null) {
                mAtkMul = weaponInst.getTemplate().getCrystalType() == CrystalType.S84
                        ? 4
                        : weaponInst.getTemplate().getCrystalType() == CrystalType.S80 ? 2 : 1;
            }

            // shot dynamic bonus
            mAtkMul = bss ? mAtkMul * 4 : mAtkMul + 1;
        }

        if (!skill.isStatic()) {
            amount += staticShotBonus + Math.sqrt(mAtkMul * effector.getMAtk(effector, null));
            amount = effected.calcStat(Stat.HEAL_EFFECT, amount, null, null);

            if (effector.isPlayable() && (skill.getItemConsumeCount() <= 0)) {
                amount *= ClassBalanceConfig.PLAYER_HEALING_SKILL_MULTIPLIERS[
                        effector.asPlayer().getPlayerClass().getId()];
            }

            // Heal critic, since CT2.3 Gracia Final.
            if (skill.isMagic() && Formulas.calcMCrit(effector.getMCriticalHit(effected, skill))) {
                amount *= 3;
            }
        }

        // Prevents overheal and negative amount.
        amount = Math.max(Math.min(amount, effected.getMaxRecoverableHp() - effected.getCurrentHp()), 0);
        if (amount != 0) {
            Health.giveHp(effected, amount);
        }

        if (effected.isPlayer()) {
            if (skill.getId() == 4051) {
                effected.tell(MessageKey.REJUVENATING_HP);
            } else {
                if (effector.isPlayer() && (effector != effected)) {
                    final MessageShownBuilder sm = MessageShown.builder(MessageKey.S2_HP_HAS_BEEN_RESTORED_BY_C1);
                    sm.text(effector.getName());
                    sm.number((int) amount);
                    effected.tell(sm.build());
                } else {
                    final MessageShownBuilder sm = MessageShown.builder(MessageKey.S1_HP_HAS_BEEN_RESTORED);
                    sm.number((int) amount);
                    effected.tell(sm.build());
                }
            }
        }
    }
}
