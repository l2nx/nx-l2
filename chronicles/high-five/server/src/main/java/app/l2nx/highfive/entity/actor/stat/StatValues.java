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
package app.l2nx.highfive.entity.actor.stat;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.enums.creature.Position;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.mechanics.stats.BaseStat;
import app.l2nx.highfive.mechanics.stats.DerivedStats;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.mechanics.stats.Stats;
import app.l2nx.highfive.mechanics.stats.Stats.Formula;
import app.l2nx.highfive.shape.Shapes;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

public final class StatValues {
    private static final Set<Stat> NEVER_NEGATIVE = Collections.unmodifiableSet(EnumSet.of(
            Stat.MAX_HP,
            Stat.MAX_MP,
            Stat.MAX_CP,
            Stat.MAGIC_DEFENCE,
            Stat.POWER_DEFENCE,
            Stat.POWER_ATTACK,
            Stat.MAGIC_ATTACK,
            Stat.POWER_ATTACK_SPEED,
            Stat.MAGIC_ATTACK_SPEED,
            Stat.SHIELD_DEFENCE,
            Stat.STAT_CON,
            Stat.STAT_DEX,
            Stat.STAT_INT,
            Stat.STAT_MEN,
            Stat.STAT_STR,
            Stat.STAT_WIT));

    private static final Formula DERIVED = StatValues::derive;
    private static final Formula AS_IT_IS = (_, _, sum) -> sum;

    private StatValues() {}

    /** @param target {@code null} when nobody is attacked: bonuses for the side of a target are left out */
    public static double of(Creature creature, Stat stat, double base, Damageable target) {
        final Stats stats = creature.getStats();
        final boolean derived = isDerived(creature, stat);
        if (!derived && !stats.changes(stat)) {
            return base;
        }

        double given = base;
        final Transform transform = Shapes.of(creature);
        if (transform != null) {
            final double transformed = transform.getStat(creature.controller(), stat);
            if (transformed > 0) {
                given = transformed;
            }
        }

        final Position side = (target != null) && stats.asksSide(stat) ? Position.getPosition(creature, target) : null;
        final double value = stats.get(stat, given, side, derived ? DERIVED : AS_IT_IS, creature);
        return (value <= 0) && NEVER_NEGATIVE.contains(stat) ? 1 : value;
    }

    private static boolean isDerived(Creature creature, Stat stat) {
        return switch (stat) {
            case ACCURACY_COMBAT, EVASION_RATE -> creature.isPlayer() || creature.isNpc() || creature.isSummon();
            case MAX_CP -> creature.isPlayer();
            case MAX_HP,
                    MAX_MP,
                    POWER_ATTACK,
                    MAGIC_ATTACK,
                    POWER_DEFENCE,
                    MAGIC_DEFENCE,
                    CRITICAL_RATE,
                    MCRITICAL_RATE,
                    POWER_ATTACK_SPEED -> creature.isPlayer() || creature.isSummon() || creature.isNpc();
            case MAGIC_ATTACK_SPEED, MOVE_SPEED ->
                creature.isPlayer()
                        || creature.isSummon()
                        || (creature.isNpc() && !GameSettings.NPC.get().speedsWithoutBonus());
            default -> false;
        };
    }

    private static double derive(Creature creature, Stat stat, double base) {
        return switch (stat) {
            case MAX_HP -> DerivedStats.maxHp(base, BaseStat.CON.calcBonus(creature));
            case MAX_CP -> DerivedStats.maxCp(base, BaseStat.CON.calcBonus(creature));
            case MAX_MP -> DerivedStats.maxMp(base, BaseStat.MEN.calcBonus(creature));
            case POWER_ATTACK -> DerivedStats.pAtk(base, BaseStat.STR.calcBonus(creature), creature.getLevelMod());
            case MAGIC_ATTACK -> DerivedStats.mAtk(base, BaseStat.INT.calcBonus(creature), creature.getLevelMod());
            case POWER_DEFENCE -> DerivedStats.pDef(base, creature.getLevelMod());
            case MAGIC_DEFENCE -> DerivedStats.mDef(base, BaseStat.MEN.calcBonus(creature), creature.getLevelMod());
            case CRITICAL_RATE -> DerivedStats.criticalRate(base, BaseStat.DEX.calcBonus(creature));
            // A player without a weapon has no magic critical rate of its own.
            case MCRITICAL_RATE ->
                creature.isPlayer() && (creature.getActiveWeaponInstance() == null)
                        ? base
                        : DerivedStats.magicCriticalRate(base, BaseStat.WIT.calcBonus(creature));
            case ACCURACY_COMBAT -> DerivedStats.accuracy(base, creature.getDEX(), creature.getLevel());
            case EVASION_RATE ->
                creature.isPlayer()
                        ? DerivedStats.playerEvasion(base, creature.getDEX(), creature.getLevel())
                        : DerivedStats.evasion(base, creature.getDEX(), creature.getLevel());
            case POWER_ATTACK_SPEED -> DerivedStats.pAtkSpd(base, BaseStat.DEX.calcBonus(creature));
            case MAGIC_ATTACK_SPEED -> DerivedStats.mAtkSpd(base, BaseStat.WIT.calcBonus(creature));
            case MOVE_SPEED -> DerivedStats.moveSpeed(base, BaseStat.DEX.calcBonus(creature));
            default -> throw new IllegalArgumentException("No formula for " + stat);
        };
    }
}
