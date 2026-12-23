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

import app.l2nx.highfive.combat.FakeDeaths;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.item.enums.ShotType;
import app.l2nx.highfive.mechanics.conditions.Condition;
import app.l2nx.highfive.mechanics.effects.DamageEffect;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.Formulas;
import app.l2nx.highfive.util.StatSet;

/**
 * Magical damage by abnormal effect implementation.
 * @author Adry_85
 */
public class MagicalDamageByAbnormal extends DamageEffect {
    public MagicalDamageByAbnormal(Condition attachCond, Condition applyCond, StatSet set, StatSet params) {
        super(attachCond, applyCond, set, params);
    }

    @Override
    public EffectType getEffectType() {
        return EffectType.MAGICAL_ATTACK;
    }

    @Override
    protected void hurt(Creature effector, Damageable effected, Skill skill) {
        FakeDeaths.getUpWhenHurt(effected);

        final boolean sps = skill.useSpiritShot() && effector.isChargedShot(ShotType.SPIRITSHOTS);
        final boolean bss = skill.useSpiritShot() && effector.isChargedShot(ShotType.BLESSED_SPIRITSHOTS);
        final boolean mcrit = Formulas.calcMCrit(effector.getMCriticalHit(effected, skill));
        final byte shld = Formulas.calcShldUse(effector, effected, skill);
        int damage = (int) Formulas.calcMagicDam(effector, effected, skill, shld, sps, bss, mcrit);

        final int buffs = effected instanceof Creature creature ? creature.getBuffCount() : 0;
        damage *= (((buffs * 0.3) + 1.3) / 4);
        hurtByMagic(effector, effected, damage, skill, mcrit);
    }
}
