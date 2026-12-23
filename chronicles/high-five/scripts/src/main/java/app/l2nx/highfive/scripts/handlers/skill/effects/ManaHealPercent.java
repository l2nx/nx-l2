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
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.mechanics.conditions.Condition;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.util.StatSet;

/**
 * Mana Heal Percent effect implementation.
 * @author UnAfraid
 */
public class ManaHealPercent extends AbstractEffect {
    private final double power;

    public ManaHealPercent(Condition attachCond, Condition applyCond, StatSet set, StatSet params) {
        super(attachCond, applyCond, set, params);

        power = params.getDouble("power", 0);
    }

    @Override
    public EffectType getEffectType() {
        return EffectType.MANAHEAL_PERCENT;
    }

    @Override
    public boolean isInstant() {
        return true;
    }

    @Override
    public void onStart(Creature effector, Creature effected, Skill skill) {
        if ((effected == null) || effected.isDead() || effected.isDoor()) {
            return;
        }

        double amount = 0;
        final double power = this.power;
        final boolean full = (power == 100.0);
        amount = full ? effected.getMaxMp() : (effected.getMaxMp() * power) / 100.0;

        // Prevents overheal and negative amount.
        amount = Math.max(Math.min(amount, effected.getMaxRecoverableMp() - effected.getCurrentMp()), 0);
        if (amount != 0) {
            Health.giveMp(effected, amount);
        }

        MessageShownBuilder sm;
        if (effector.getObjectId() != effected.getObjectId()) {
            sm = MessageShown.builder(MessageKey.S2_MP_HAS_BEEN_RESTORED_BY_C1);
            sm.text(effector.getName());
        } else {
            sm = MessageShown.builder(MessageKey.S1_MP_HAS_BEEN_RESTORED);
        }

        sm.number((int) amount);
        effected.tell(sm.build());
    }
}
