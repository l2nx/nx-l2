/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.skill;

import app.l2nx.highfive.config.ClassBalanceSettings;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ShotType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.Formulas;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.skill.view.CastPaid;

/** What a cast takes: time, MP, HP, items, and the readiness of its skill. */
final class CastPrice {
    /** The client draws no shorter gesture of a magic and of a physical skill. */
    private static final int SHORTEST_MAGIC_MILLIS = 550;

    private static final int SHORTEST_PHYSICAL_MILLIS = 500;

    private CastPrice() {}

    static int millisOf(Creature caster, Skill skill) {
        final int whole = skill.getHitTime() + skill.getCoolTime();
        int millis = whole;
        if (!skill.isChanneling() || (skill.getChannelingSkillId() == 0)) {
            if (!skill.isStatic()) {
                millis = Formulas.calcAtkSpd(caster, skill, millis);
            }
            if (skill.isMagic()
                    && (caster.isChargedShot(ShotType.SPIRITSHOTS)
                            || caster.isChargedShot(ShotType.BLESSED_SPIRITSHOTS))) {
                millis = (int) (0.6 * millis);
            }
        }
        if (skill.isMagic() && (whole > SHORTEST_MAGIC_MILLIS) && (millis < SHORTEST_MAGIC_MILLIS)) {
            return SHORTEST_MAGIC_MILLIS;
        }
        if (!skill.isStatic() && (whole >= SHORTEST_PHYSICAL_MILLIS) && (millis < SHORTEST_PHYSICAL_MILLIS)) {
            return SHORTEST_PHYSICAL_MILLIS;
        }
        return millis;
    }

    /** Takes the first part of the MP too; the cooldown in milliseconds. */
    static int startCooldown(Creature caster, Skill skill) {
        final int millis = cooldownOf(caster, skill);
        final int mp = caster.getStat().getMpInitialConsume(skill);
        if (mp > 0) {
            caster.getStatus().reduceMp(mp);
            caster.tell(new CastPaid(caster.getObjectId(), (int) caster.getCurrentMp(), null));
        }
        if (millis <= 10) {
            return millis;
        }
        if (Formulas.calcSkillMastery(caster, skill)) {
            if (caster.isPlayable()) {
                caster.tell(MessageKey.A_SKILL_IS_READY_TO_BE_USED_AGAIN);
            }
            Cooldowns.holdBack(caster, skill, 100);
            return 100;
        }
        if (millis > 1_000) {
            Cooldowns.start(caster, skill, millis);
        } else {
            Cooldowns.holdBack(caster, skill, millis);
        }
        return millis;
    }

    private static int cooldownOf(Creature caster, Skill skill) {
        int millis = skill.getReuseDelay();
        if (!skill.isStaticReuse() && !skill.isStatic()) {
            final Stat rate =
                    skill.isMagic() ? Stat.MAGIC_REUSE_RATE : skill.isPhysical() ? Stat.P_REUSE : Stat.DANCE_REUSE;
            millis = (int) (millis * caster.calcStat(rate, 1, null, null));
        }
        if (caster.isPlayable()) {
            millis = (int) (millis
                    * ClassBalanceSettings.factorOf(
                            GameSettings.CLASS_BALANCE.get().reuse(),
                            caster.controller().getPlayerClass()));
        }
        return millis;
    }

    static boolean pay(Creature caster, Skill skill) {
        // Before anything is taken for it.
        if ((caster instanceof Player player) && !player.getInventory().hasEnergyFor(skill)) {
            return false;
        }
        if (caster.isPlayable()
                && (skill.getItemConsumeId() > 0)
                && !caster.asPlayable().useUpFor(skill)) {
            return false;
        }
        return !(caster instanceof Player player) || player.getInventory().spendTalisman(skill);
    }

    static boolean payForTheHit(Creature caster, Skill skill) {
        final double mp = caster.getStat().getMpConsume(skill);
        if (mp > 0) {
            if (mp > caster.getCurrentMp()) {
                caster.tell(MessageKey.NOT_ENOUGH_MP);
                return false;
            }
            caster.getStatus().reduceMp(mp);
        }
        final double hp = skill.getHpConsume();
        if (hp > 0) {
            if (hp >= caster.getCurrentHp()) {
                caster.tell(MessageKey.NOT_ENOUGH_HP);
                return false;
            }
            caster.getStatus().payHp(hp);
        }
        if ((mp > 0) || (hp > 0)) {
            caster.tell(new CastPaid(
                    caster.getObjectId(),
                    mp > 0 ? (int) caster.getCurrentMp() : null,
                    hp > 0 ? (int) caster.getCurrentHp() : null));
        }
        if (caster instanceof Player player) {
            if (skill.getChargeConsumeCount() > 0) {
                Charges.spend(player, skill.getChargeConsumeCount());
            }
            if (skill.getMaxSoulConsumeCount() > 0) {
                Souls.spend(player, skill);
            }
        }
        return true;
    }
}
