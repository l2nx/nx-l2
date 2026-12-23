/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.NpcConfig;
import app.l2nx.highfive.config.custom.FakePlayersConfig;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.stats.Formulas;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.world.combat.Hostility;

/** One blow of a swing on its way. It lands only when both still stand where they can reach each other. */
record Blow(Creature attacker, Creature target, int damage, boolean critical, boolean missed, boolean rechargesShots)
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
                || Parting.haveParted(attacker, target)
                || (!attacker.isInSurroundingRegion(target) && !attacker.isDoor());
    }

    private void rechargeShots() {
        if (rechargesShots) {
            attacker.rechargeShots(true, false);
        }
    }

    private void land() {
        if (missed) {
            if (target.hasAI()) {
                target.getAI().notifyActionEvaded(attacker);
            }
            attacker.notifyAttackAvoid(target, false);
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
        if (!target.isRaid()
                || !target.giveRaidCurse()
                || NpcConfig.RAID_DISABLE_CURSE
                || (attacker.getLevel() <= (target.getLevel() + 8))) {
            return false;
        }
        attacker.abortAttack();
        attacker.abortCast();
        attacker.getAI().setIntentionIdle();
        CommonSkill.RAID_CURSE2.getSkill().applyEffects(target, attacker);
        return true;
    }

    private void hurt(int taken) {
        final Weapon weapon = attacker.getActiveWeaponItem();
        final boolean fromAfar = (weapon != null)
                && ((weapon.getItemType() == WeaponType.BOW) || (weapon.getItemType() == WeaponType.CROSSBOW));
        final int reflected = fromAfar ? 0 : reflectedOf(taken);
        target.reduceCurrentHp(taken, attacker, null);
        target.notifyDamageReceived(taken, attacker, null, critical, false);
        if (reflected > 0) {
            attacker.reduceCurrentHp(reflected, target, true, false, null);
            attacker.notifyDamageReceived(reflected, target, null, critical, false);
        }
        if (!fromAfar) {
            absorb(taken);
        }

        if (target.hasAI()) {
            target.getAI().notifyActionAttacked(attacker);
        }
        attacker.getAI().clientStartAutoAttack();
        if (attacker.isSummon() && (attacker.asSummon().getOwner() != null)) {
            attacker.asSummon().getOwner().getAI().clientStartAutoAttack();
        }
        if (!target.isRaid() && Formulas.calcAtkBreak(target, taken)) {
            target.breakAttack();
            target.breakCast();
        }
        attacker.castTriggersOfAHit(target, critical);
        if (critical && (weapon != null)) {
            weapon.castOnCriticalSkill(attacker, target);
        }
    }

    private int reflectedOf(int taken) {
        // Reflected damage would kill a player far above the raid, and the raid would drop nothing.
        final Player player = attacker.controller();
        if (target.isInvul()
                || (target.isRaid() && (player != null) && (player.getLevel() > (target.getLevel() + 8)))) {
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
            attacker.setCurrentHp(attacker.getCurrentHp() + hp);
        }
        int mp = shareOf(taken, Stat.ABSORB_MANA_DAMAGE_PERCENT);
        if (mp > 0) {
            mp = Math.min(mp, (int) (attacker.getStat().getMaxRecoverableMp() - attacker.getCurrentMp()));
        }
        if (mp > 0) {
            attacker.setCurrentMp(attacker.getCurrentMp() + mp);
        }
    }

    private int shareOf(int taken, Stat percent) {
        return (int) ((attacker.calcStat(percent, 0, null, null) / 100.) * taken);
    }
}
