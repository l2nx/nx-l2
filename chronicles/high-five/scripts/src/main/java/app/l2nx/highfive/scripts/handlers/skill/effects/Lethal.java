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

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Damage;
import app.l2nx.highfive.combat.DamageRule;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.Formulas;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.util.StatSet;

/**
 * Lethal effect implementation.
 * @author Adry_85
 */
public class Lethal extends AbstractEffect {
    private final int fullLethal;
    private final int halfLethal;

    public Lethal(StatSet set, StatSet params) {
        super(set, params);

        fullLethal = params.getInt("fullLethal", 0);
        halfLethal = params.getInt("halfLethal", 0);
    }

    @Override
    public boolean isInstant() {
        return true;
    }

    @Override
    public void onStart(Creature effector, Creature effected, Skill skill) {
        if (effector.isPlayer() && !effector.getAccessLevel().canGiveDamage()) {
            return;
        }

        if (skill.getMagicLevel() < (effected.getLevel() - 6)) {
            return;
        }

        if (((effected instanceof Npc npc) && !npc.isLethalable()) || effected.isInvul()) {
            return;
        }

        if ((effected instanceof DamageRule rule) && (effected.isDead() || !rule.canBeHurtBy(effector, false, skill))) {
            return;
        }

        final double chanceMultiplier = Formulas.calcAttributeBonus(effector, effected, skill)
                * Formulas.calcGeneralTraitBonus(effector, effected, skill.getTraitType(), false);

        // Lethal Strike
        if (ClockBridge.random().nextInt(100) < (fullLethal * chanceMultiplier)) {
            // for Players CP and HP is set to 1.
            if (effected.isPlayer()) {
                Damage.announce(effected, effected.getCurrentHp() - 1, effector, skill, true, false);
                Health.setCp(effected, 1);
                Health.setHp(effected, 1);
                effected.tell(MessageKey.LETHAL_STRIKE);
            }
            // For Monsters HP is set to 1.
            else if (effected.isMonster() || effected.isSummon()) {
                Damage.announce(effected, effected.getCurrentHp() - 1, effector, skill, true, false);
                Health.setHp(effected, 1);
            }

            effector.tell(MessageKey.YOUR_LETHAL_STRIKE_WAS_SUCCESSFUL);
        }
        // Half-Kill
        else if (ClockBridge.random().nextInt(100) < (halfLethal * chanceMultiplier)) {
            // for Players CP is set to 1.
            if (effected.isPlayer()) {
                Health.setCp(effected, 1);
                effected.tell(MessageKey.HALF_KILL);
                effected.tell(MessageKey.YOUR_CP_WAS_DRAINED_BECAUSE_YOU_WERE_HIT_WITH_A_HALF_KILL_SKILL);
            }
            // For Monsters HP is set to 50%.
            else if (effected.isMonster() || effected.isSummon()) {
                Damage.announce(effected, effected.getCurrentHp() * 0.5, effector, skill, true, false);
                Health.setHp(effected, effected.getCurrentHp() * 0.5);
            }

            effector.tell(MessageKey.HALF_KILL);
        }
    }
}
