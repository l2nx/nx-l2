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
import app.l2nx.highfive.entity.actor.stat.StatChanges;
import app.l2nx.highfive.mechanics.conditions.Condition;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.EffectCalculationType;
import app.l2nx.highfive.mechanics.stats.Modifier.Op;
import app.l2nx.highfive.mechanics.stats.ModifierTemplate;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.util.StatSet;
import lombok.extern.slf4j.Slf4j;

/**
 * @author Zealar
 */
@Slf4j
public class MaxHp extends AbstractEffect {
    private final double power;
    private final EffectCalculationType type;
    private final boolean heal;

    public MaxHp(Condition attachCond, Condition applyCond, StatSet set, StatSet params) {
        super(attachCond, applyCond, set, params);

        type = params.getEnum("type", EffectCalculationType.class, EffectCalculationType.DIFF);
        switch (type) {
            case DIFF: {
                power = params.getInt("power", 0);
                break;
            }
            default: {
                power = 1 + (params.getInt("power", 0) / 100.0);
            }
        }

        addModifier(new ModifierTemplate(
                null, null, Stat.MAX_HP, type == EffectCalculationType.DIFF ? Op.ADD : Op.MUL, power));
        heal = params.getBoolean("heal", false);
        if (params.isEmpty()) {
            log.warn("Must have parameters.");
        }
    }

    @Override
    public void onStart(Creature effector, Creature effected, Skill skill) {
        final double currentHp = effected.getCurrentHp();
        double amount = power;

        switch (type) {
            case DIFF: {
                StatChanges.put(effected, this, modifiers(effector, effected, skill));
                if (heal) {
                    Health.setHp(effected, (currentHp + power));
                }
                break;
            }
            case PER: {
                final double maxHp = effected.getMaxHp();
                StatChanges.put(effected, this, modifiers(effector, effected, skill));
                if (heal) {
                    amount = (power - 1) * maxHp;
                    Health.setHp(effected, currentHp + amount);
                }
                break;
            }
        }

        if (heal) {
            if ((effector != null) && (effector != effected)) {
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
