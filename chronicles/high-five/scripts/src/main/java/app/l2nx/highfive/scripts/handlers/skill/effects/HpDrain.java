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

import app.l2nx.highfive.combat.Damage;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.item.enums.ShotType;
import app.l2nx.highfive.mechanics.conditions.Condition;
import app.l2nx.highfive.mechanics.effects.DamageEffect;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.Formulas;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.world.combat.Hostility;

/**
 * HP Drain effect implementation.
 * @author Adry_85
 */
public class HpDrain extends DamageEffect {
    private final double power;

    public HpDrain(Condition attachCond, Condition applyCond, StatSet set, StatSet params) {
        super(attachCond, applyCond, set, params);

        power = params.getDouble("power", 0);
    }

    @Override
    public EffectType getEffectType() {
        return EffectType.HP_DRAIN;
    }

    @Override
    public void onStart(Creature effector, Creature effected, Skill skill) {
        if (effector.isAffectedByAbnormalType(AbnormalType.INVINCIBILITY)
                || effector.isAffectedByAbnormalType(AbnormalType.ABNORMAL_INVINCIBILITY)
                || !Hostility.takesDamage(effected)) {
            return;
        }

        final boolean sps = skill.useSpiritShot() && effector.isChargedShot(ShotType.SPIRITSHOTS);
        final boolean bss = skill.useSpiritShot() && effector.isChargedShot(ShotType.BLESSED_SPIRITSHOTS);
        final boolean mcrit = Formulas.calcMCrit(effector.getMCriticalHit(effected, skill));
        final byte shld = Formulas.calcShldUse(effector, effected, skill);
        final int damage = (int) Formulas.calcMagicDam(effector, effected, skill, shld, sps, bss, mcrit);
        int drain = 0;
        final int cp = (int) effected.getCurrentCp();
        final int hp = (int) effected.getCurrentHp();
        if (cp > 0) {
            drain = (damage < cp) ? 0 : (damage - cp);
        } else if (damage > hp) {
            drain = hp;
        } else {
            drain = damage;
        }

        final double hpAdd = (power * drain);
        final double hpFinal = ((effector.getCurrentHp() + hpAdd) > effector.getMaxHp()
                ? effector.getMaxHp()
                : (effector.getCurrentHp() + hpAdd));
        if (!effector.isDead()) {
            Health.setHp(effector, hpFinal);
        }

        if (damage > 0) {
            // Manage attack or cast break of the target (calculating rate, sending message...)
            if (!effected.isRaid() && Formulas.calcAtkBreak(effected, damage)) {
                effected.breakAttack();
                effected.breakCast();
            }

            effector.sendDamageMessage(effected, damage, mcrit, false, false);
            effected.reduceCurrentHp(damage, effector, skill);
            Damage.announce(effected, damage, effector, skill, mcrit, false);
        }
    }
}
