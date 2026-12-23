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
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.mechanics.conditions.Condition;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.util.StatSet;

/**
 * Damage Over Time Percent effect implementation.
 * @author Adry_85
 */
public class DamOverTimePercent extends AbstractEffect {
    private final boolean canKill;
    private final double power;

    public DamOverTimePercent(Condition attachCond, Condition applyCond, StatSet set, StatSet params) {
        super(attachCond, applyCond, set, params);

        canKill = params.getBoolean("canKill", false);
        power = params.getDouble("power", 0);
    }

    @Override
    public EffectType getEffectType() {
        return EffectType.DMG_OVER_TIME_PERCENT;
    }

    @Override
    public boolean onActionTime(Creature effector, Creature effected, Skill skill) {
        if (effected.isDead()) {
            return false;
        }

        double damage = effected.getCurrentHp() * power * getTicksMultiplier();
        if (damage >= (effected.getCurrentHp() - 1)) {
            if (skill.isToggle()) {
                effected.tell(MessageKey.YOUR_SKILL_HAS_BEEN_CANCELED_DUE_TO_LACK_OF_HP);
                return false;
            }

            // For DOT skills that will not kill effected player.
            if (!canKill) {
                // Fix for players dying by DOTs if HP < 1 since reduceCurrentHP method will kill them.
                if (effected.getCurrentHp() <= 1) {
                    return skill.isToggle();
                }

                damage = effected.getCurrentHp() - 1;
            }
        }

        effected.reduceCurrentHpByDOT(damage, effector, skill);
        Damage.announce(effected, damage, effector, skill, false, true);
        return skill.isToggle();
    }
}
