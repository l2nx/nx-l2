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
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.item.enums.ShotType;
import app.l2nx.highfive.mechanics.conditions.Condition;
import app.l2nx.highfive.mechanics.effects.DamageEffect;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.Formulas;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.world.combat.Hostility;

/**
 * Magical damage MP effect.
 * @author Adry_85
 */
public class MagicalDamageMp extends DamageEffect {
    public MagicalDamageMp(Condition attachCond, Condition applyCond, StatSet set, StatSet params) {
        super(attachCond, applyCond, set, params);
    }

    @Override
    protected boolean lands(Creature effector, Damageable effected, Skill skill) {
        if (effected.isInvul()) {
            return false;
        }

        // A door has no MP.
        if (!(effected instanceof Creature target) || !Formulas.calcMagicAffected(effector, target, skill)) {
            if (effector.isPlayer()) {
                effector.tell(MessageKey.YOUR_ATTACK_HAS_FAILED);
            }

            if (effected.isPlayer()) {
                final MessageShownBuilder sm = MessageShown.builder(MessageKey.C1_RESISTED_C2_S_MAGIC);
                sm.text(effected.getName());
                sm.text(effector.getName());
                effected.tell(sm.build());
            }

            return false;
        }

        return true;
    }

    @Override
    public EffectType getEffectType() {
        return EffectType.MAGICAL_ATTACK;
    }

    @Override
    protected void hurt(Creature effector, Damageable target, Skill skill) {
        // Only one with MP gets here.
        final Creature effected = (Creature) target;
        if (!Hostility.takesDamage(effected)) {
            return;
        }

        final boolean sps = skill.useSpiritShot() && effector.isChargedShot(ShotType.SPIRITSHOTS);
        final boolean bss = skill.useSpiritShot() && effector.isChargedShot(ShotType.BLESSED_SPIRITSHOTS);
        final byte shld = Formulas.calcShldUse(effector, effected, skill);
        final boolean mcrit = Formulas.calcMCrit(effector.getMCriticalHit(effected, skill));
        final double damage = Formulas.calcManaDam(effector, effected, skill, shld, sps, bss, mcrit);
        final double mp = (damage > effected.getCurrentMp() ? effected.getCurrentMp() : damage);
        if (damage > 0) {
            effected.stopEffectsOnDamage(true);
            Health.setMp(effected, effected.getCurrentMp() - mp);
        }

        if (effected.isPlayer()) {
            final MessageShownBuilder sm = MessageShown.builder(MessageKey.S2_S_MP_HAS_BEEN_DRAINED_BY_C1);
            sm.text(effector.getName());
            sm.number((int) mp);
            effected.tell(sm.build());
        }

        if (effector.isPlayer()) {
            final MessageShownBuilder sm2 = MessageShown.builder(MessageKey.YOUR_OPPONENT_S_MP_WAS_REDUCED_BY_S1);
            sm2.number((int) mp);
            effector.tell(sm2.build());
        }
    }
}
