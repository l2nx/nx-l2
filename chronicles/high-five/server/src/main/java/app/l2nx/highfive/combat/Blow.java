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

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.custom.FakePlayersConfig;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.mechanics.options.SkillTriggers;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.world.combat.Hostility;

/** One blow of a swing on its way. It lands only when both still stand where they can reach each other. */
record Blow(Creature attacker, Damageable target, int damage, boolean critical, boolean missed, boolean rechargesShots)
        implements Runnable {
    @Override
    public void run() {
        if (!attacker.isSpawned()) {
            return;
        }
        if (attacker.isAlikeDead()) {
            attacker.getAI().notifyActionCancel();
            return;
        }
        if (attacker.isFakePlayer() && !FakePlayersConfig.FAKE_PLAYER_AGGRO_FPC && target.isFakePlayer()) {
            return;
        }
        if (isTargetGone()) {
            rechargeShots();
            attacker.getAI().notifyActionCancel();
            attacker.tell(ActionCancelled.INSTANCE);
            return;
        }
        land();
        rechargeShots();
    }

    private boolean isTargetGone() {
        return target.isDead()
                || (attacker.isNpc() && target.isAlikeDead())
                || !attacker.isInWorldWith(target)
                || !attacker.isInSurroundingRegion(target);
    }

    private void rechargeShots() {
        if (rechargesShots) {
            attacker.rechargeShots(true, false);
        }
    }

    private void land() {
        if (missed) {
            if (target instanceof Creature defender) {
                if (defender.hasAI()) {
                    defender.getAI().notifyActionEvaded(attacker);
                }
                attacker.notifyAttackAvoid(defender, false);
            }
        }

        // Nothing follows from a blow that takes no HP: no absorption, no reflection, no hate.
        final int taken = Hostility.takesDamage(target) ? damage : 0;
        attacker.sendDamageMessage(target, taken, false, critical, missed);
        final boolean cursed = punishByTheRaid();
        if (target instanceof Player enemy) {
            enemy.getAI().clientStartAutoAttack();
        }
        // The drop is shared by the damage, so a cursed attacker does none.
        if (!missed && !cursed && (taken > 0)) {
            hurt(taken);
        }
    }

    /** Whoever attacks a raid more than 8 levels below its own turns to stone; answers whether that was so. */
    private boolean punishByTheRaid() {
        if (!(target instanceof Creature raid)
                || !raid.isRaid()
                || !raid.giveRaidCurse()
                || GameSettings.RAID_BOSS_SUPPORT.get().withoutCurse()
                || (attacker.getLevel() <= (target.getLevel() + 8))) {
            return false;
        }
        attacker.abortAttack();
        attacker.abortCast();
        attacker.getAI().setIntentionIdle();
        CommonSkill.RAID_CURSE2.getSkill().applyEffects(raid, attacker);
        return true;
    }

    private void hurt(int taken) {
        final Weapon weapon = attacker.getActiveWeaponItem();
        final boolean fromAfar = (weapon != null)
                && ((weapon.getItemType() == WeaponType.BOW) || (weapon.getItemType() == WeaponType.CROSSBOW));
        final int reflected = fromAfar ? 0 : reflectedOf(taken);
        Damage.strike(target, taken, attacker, null);
        Damage.announce(target, taken, attacker, null, critical, false);
        if ((reflected > 0) && (target instanceof Creature defender)) {
            attacker.reduceCurrentHp(reflected, defender, true, false, null);
            Damage.announce(attacker, reflected, defender, null, critical, false);
        }
        if (!fromAfar) {
            absorb(taken);
        }

        CreatureAI.tellOfAnAttack(target, attacker);
        attacker.getAI().clientStartAutoAttack();
        if (attacker.isSummon() && (attacker.asSummon().getOwner() != null)) {
            attacker.asSummon().getOwner().getAI().clientStartAutoAttack();
        }
        Damage.disturb(target, taken);
        SkillTriggers.castWithAHit(attacker, target, critical);
        if (critical && (weapon != null)) {
            weapon.castOnCriticalSkill(attacker, target);
        }
    }

    private int reflectedOf(int taken) {
        if (!(target instanceof Creature defender)) {
            return 0;
        }
        // Reflected damage would kill a player far above the raid, and the raid would drop nothing.
        final Player player = attacker.controller();
        if (target.isInvul()
                || (defender.isRaid() && (player != null) && (player.getLevel() > (target.getLevel() + 8)))) {
            return 0;
        }
        final double percent = target.calcStat(Stat.REFLECT_DAMAGE_PERCENT, 0, null, null);
        return percent > 0 ? Math.min((int) ((percent / 100.) * taken), target.getMaxHp()) : 0;
    }

    private void absorb(int taken) {
        int hp = shareOf(taken, Stat.ABSORB_DAMAGE_PERCENT);
        if (hp > 0) {
            hp = Math.min(hp, (int) (attacker.getStat().getMaxRecoverableHp() - attacker.getCurrentHp()));
        }
        if (hp > 0) {
            Health.giveHp(attacker, hp);
        }
        int mp = shareOf(taken, Stat.ABSORB_MANA_DAMAGE_PERCENT);
        if (mp > 0) {
            mp = Math.min(mp, (int) (attacker.getStat().getMaxRecoverableMp() - attacker.getCurrentMp()));
        }
        if (mp > 0) {
            Health.giveMp(attacker, mp);
        }
    }

    private int shareOf(int taken, Stat percent) {
        return (int) ((attacker.calcStat(percent, 0, null, null) / 100.) * taken);
    }
}
