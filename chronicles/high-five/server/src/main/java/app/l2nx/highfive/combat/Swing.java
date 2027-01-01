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
package app.l2nx.highfive.combat;

import app.l2nx.highfive.combat.view.AttackStarted;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.mechanics.effects.EffectFlag;
import app.l2nx.highfive.mechanics.stats.Formulas;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.combat.Hostility;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Decides the blows of one swing by the kind of the weapon, and lets each land in its time. */
final class Swing {
    private static final double WHOLE = 100;
    /** Each of the two blows of dual weapons and fists. */
    private static final double HALF = 50;
    /** The first enemy beside the target of a pole, and every further one gets less by {@link #FARTHER}. */
    private static final double BESIDE = 85;

    private static final double FARTHER = 1.15;

    /** A look takes each cell of the way, and behind a shut gate a whole crowd may stand out of sight. */
    private static final int MOST_OUT_OF_SIGHT = 20;

    private final Creature attacker;
    private final Damageable target;
    /** {@code null} without a soulshot. */
    private final Integer shotGrade;

    private final List<AttackStarted.Blow> blows = new ArrayList<>(2);
    private boolean hits;

    Swing(Creature attacker, Damageable target, Integer shotGrade) {
        this.attacker = attacker;
        this.target = target;
        this.shotGrade = shotGrade;
    }

    void strike(int millisToLand) {
        blow(target, misses(target), WHOLE, millisToLand, true);
    }

    void strikeTwice(int millis) {
        final boolean firstMisses = misses(target);
        final boolean secondMisses = misses(target);
        blow(target, firstMisses, HALF, millis / 2, true);
        blow(target, secondMisses, HALF, millis, false);
    }

    void shoot(boolean bolt, int millisToLand) {
        final boolean misses = misses(target);
        if (attacker instanceof Player player) {
            Ammunition.useOne(player);
        }
        // A bow does less from up close and more from afar, a crossbow does not.
        final double percent = bolt || !GameSettings.COMBAT.get().bowByDistance()
                ? WHOLE
                : WHOLE * ((attacker.calculateDistance3D(target) / 4_000) + 0.8);
        blow(target, misses, percent, millisToLand, true);
    }

    void strikeAround(int millisToLand) {
        strike(millisToLand);
        if (attacker.isAffected(EffectFlag.POLEARM_SINGLE_TARGET)) {
            return;
        }
        // Above 1 it counts the enemies beside the target; 1 is everybody without Polearm Mastery.
        int left = (int) attacker.calcStat(Stat.ATTACK_COUNT_MAX, 1, null, null);
        if (left <= 1) {
            return;
        }
        final double heading = LocationUtil.convertHeadingToDegree(attacker.getHeading());
        final int angle = attacker.getStat().getPhysicalAttackAngle();
        double percent = BESIDE;
        int outOfSight = 0;
        for (Damageable beside : World.getVisibleObjectsInRange(
                attacker, Damageable.class, attacker.getStat().getPhysicalAttackRange())) {
            if ((beside == target)
                    || !isEnemy(beside)
                    || (degreesBetween(attacker.calculateDirectionTo(beside), heading) > angle)) {
                continue;
            }
            // Last, for its price.
            if (!Geo.canSee(attacker, beside)) {
                if (++outOfSight >= MOST_OUT_OF_SIGHT) {
                    return;
                }
                continue;
            }
            Replication.attacked(attacker, beside);
            blow(beside, misses(beside), percent, millisToLand, false);
            percent /= FARTHER;
            if (--left <= 0) {
                return;
            }
        }
    }

    /** The shorter way round, for two directions from 0 to 360. */
    private static double degreesBetween(double one, double other) {
        final double difference = Math.abs(one - other);
        return Math.min(difference, 360 - difference);
    }

    private boolean isEnemy(Damageable beside) {
        if (beside.isAlikeDead() || !Hostility.attacksOnClick(attacker, beside)) {
            return false;
        }
        if (beside.isPet()
                && (attacker instanceof Player player)
                && (beside.asPet().getOwner() == player)) {
            return false;
        }
        if (!attacker.isAttackable()) {
            return true;
        }
        return beside.isPlayer()
                ? !target.isAttackable()
                : !beside.isAttackable() || attacker.asAttackable().isChaos();
    }

    private boolean misses(Damageable of) {
        return Formulas.calcHitMiss(attacker, of);
    }

    private void blow(Damageable on, boolean misses, double percent, int millisToLand, boolean rechargesShots) {
        final boolean soulshot = shotGrade != null;
        byte shield = 0;
        boolean critical = false;
        int damage = 0;
        if (!misses) {
            shield = Formulas.calcShldUse(attacker, on);
            critical = Formulas.calcCrit(attacker, on);
            damage = (int) Formulas.calcPhysDam(attacker, on, null, shield, critical, soulshot);
            damage = (int) ((damage * percent) / WHOLE);
            hits = true;
        }
        blows.add(AttackStarted.Blow.builder()
                .targetHandle(on.getObjectId())
                .damage(damage)
                .missed(misses)
                .critical(critical)
                .blocked(shield > 0)
                .shotGrade(shotGrade)
                .build());
        WorldPartition.loop()
                .schedule(
                        new Blow(attacker, on, damage, critical, misses, rechargesShots),
                        millisToLand,
                        TimeUnit.MILLISECONDS);
    }

    /** At least one blow does not miss. */
    boolean hits() {
        return hits;
    }

    AttackStarted shown() {
        return AttackStarted.builder()
                .handle(attacker.getObjectId())
                .place(new ObjectPlace(attacker))
                .targetPlace(new ObjectPlace(target))
                .blows(blows)
                .build();
    }
}
