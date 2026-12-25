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
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.custom.ChampionMonstersConfig;
import app.l2nx.highfive.config.custom.OfflineTradeConfig;
import app.l2nx.highfive.data.sql.OfflineTraderTable;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Postures;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.managers.DuelManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureDamageDealt;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureDamageReceived;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.mechanics.stats.Formulas;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.combat.Hostility;

/**
 * The one way in which HP goes down: a blow, a wound that goes on, the price of a skill. Each kind of target has a method, to be read
 * from top to bottom; the end of all of them is {@link #lose}, but a player has an end of its own.
 */
public final class Damage {
    /** How far a servitor or a companion may stand to take its share. */
    private static final int SHARING_RANGE = 1_000;
    /** Less HP than this is none. */
    private static final double ALIVE = 0.5;

    private static final int ARCANE_SHIELD = 1_556;
    private static final double ABSORBED = -1;

    private Damage() {}

    /**
     * How it comes. There are only so many ways, all of them made once: a blow at each of 2,500 targets leaves nothing to collect.
     *
     * @param wakes whether it ends a sleep and the like
     * @param overTime a wound that goes on: it tells nobody and ends no stun
     * @param price paid by the target itself for a skill: it wakes nobody, ends nothing and kills no player
     * @param pastCp straight to the HP
     */
    private record Manner(boolean wakes, boolean overTime, boolean price, boolean pastCp) {
        private static final Manner[] ALL = new Manner[16];

        static {
            for (int i = 0; i < ALL.length; i++) {
                ALL[i] = new Manner((i & 1) != 0, (i & 2) != 0, (i & 4) != 0, (i & 8) != 0);
            }
        }

        static Manner of(boolean wakes, boolean overTime, boolean price, boolean pastCp) {
            return ALL[(wakes ? 1 : 0) | (overTime ? 2 : 0) | (price ? 4 : 0) | (pastCp ? 8 : 0)];
        }

        /** Neither a wound that goes on nor a price: those hurt the invulnerable too. */
        boolean isABlow() {
            return !overTime && !price;
        }
    }

    /** A blow or a skill, which its target is told of. */
    public static void strike(Damageable target, double amount, Creature attacker, Skill skill) {
        deal(target, amount, attacker, true, false, skill);
        if ((target instanceof Summon summon) && (summon.getOwner() != null) && (attacker != null)) {
            summon.tell(MessageShown.builder(MessageKey.C1_HAS_RECEIVED_S3_DAMAGE_FROM_C2)
                    .npc(summon.getId())
                    .text(attacker.getName())
                    .number((int) amount)
                    .build());
        } else if (target instanceof DamageRule rule) {
            rule.struck();
        }
    }

    public static void deal(
            Damageable target, double amount, Creature attacker, boolean wakes, boolean overTime, Skill skill) {
        double taken = amount;
        if (target instanceof DamageRule rule) {
            if (!rule.canBeHurtBy(attacker, overTime, skill)) {
                return;
            }
            taken = rule.takenOf(amount);
        }
        final boolean price = (target instanceof Player) && (skill != null) && skill.isToggle();
        final boolean pastCp = (skill != null) && skill.getDmgDirectlyToHP();
        final Manner manner = Manner.of(wakes, overTime, price, pastCp);
        switch (target) {
            case Player player -> {
                hurt(player, taken, attacker, manner);
                player.setBeastsOn(attacker);
            }
            case Attackable attackable -> {
                attackable.noteDamage(taken, attacker, skill);
                hurt(attackable, taken / toughnessOf(attackable), attacker, manner);
            }
            case Npc npc -> hurt(npc, taken, attacker, manner);
            case Summon summon -> hurt(summon, taken, attacker, manner);
            case Creature other -> lose(other, taken, attacker, manner);
            case Door door -> hurt(door, taken, attacker);
        }
    }

    /** It may break off what the target is doing. */
    public static void disturb(Damageable target, double damage) {
        if ((target instanceof Creature creature) && !creature.isRaid() && Formulas.calcAtkBreak(creature, damage)) {
            creature.breakAttack();
            creature.breakCast();
        }
    }

    /** Tells the scripts and the skills that wait for it, after the damage and even when a rule of the target let none through. */
    public static void announce(
            Damageable target, double damage, Creature attacker, Skill skill, boolean critical, boolean overTime) {
        if (!Hostility.takesDamage(target)) {
            return;
        }
        if (damage > 0) {
            FakeDeaths.getUpWhenHurt(target);
        }
        if ((attacker != null)
                && EventDispatcher.getInstance().hasListener(EventType.ON_CREATURE_DAMAGE_DEALT, attacker)) {
            EventDispatcher.getInstance()
                    .notifyEvent(
                            OnCreatureDamageDealt.builder()
                                    .attacker(attacker)
                                    .target(target)
                                    .damage(damage)
                                    .skill(skill)
                                    .critical(critical)
                                    .damageOverTime(overTime)
                                    .build(),
                            attacker);
        }
        if ((target instanceof Creature creature)
                && EventDispatcher.getInstance().hasListener(EventType.ON_CREATURE_DAMAGE_RECEIVED, creature)) {
            EventDispatcher.getInstance()
                    .notifyEventAsync(
                            OnCreatureDamageReceived.builder()
                                    .attacker(attacker)
                                    .target(creature)
                                    .damage(damage)
                                    .skill(skill)
                                    .critical(critical)
                                    .damageOverTime(overTime)
                                    .build(),
                            creature);
        }
    }

    /** The HP a skill costs; the caster has more. */
    public static void pay(Creature caster, double hp) {
        final Manner manner = Manner.of(true, false, true, false);
        switch (caster) {
            case Player player -> hurt(player, hp, caster, manner);
            case Attackable attackable -> hurt(attackable, hp, caster, manner);
            case Npc npc -> hurt(npc, hp, caster, manner);
            case Summon summon -> hurt(summon, hp, caster, manner);
            default -> lose(caster, hp, caster, manner);
        }
    }

    private static Player playerBehind(Creature attacker) {
        return attacker == null ? null : attacker.controller();
    }

    private static boolean isForbidden(Creature attacker) {
        final Player player = playerBehind(attacker);
        return (player != null) && player.isGM() && !player.getAccessLevel().canGiveDamage();
    }

    /** CP stand only between players. */
    private static boolean isOfAPlayer(Creature attacker) {
        return attacker.isPlayable() || attacker.isFakePlayer();
    }

    private static int toughnessOf(Attackable attackable) {
        return ChampionMonstersConfig.CHAMPION_ENABLE
                        && attackable.isChampion()
                        && (ChampionMonstersConfig.CHAMPION_HP != 0)
                ? ChampionMonstersConfig.CHAMPION_HP
                : 1;
    }

    private static void hurt(Attackable attackable, double amount, Creature attacker, Manner manner) {
        if (attackable.isDead()) {
            return;
        }
        if ((amount > 0) && attackable.isOverhit()) {
            attackable.setOverhitValues(attacker, amount);
        } else {
            attackable.overhitEnabled(false);
        }
        hurt((Npc) attackable, amount, attacker, manner);
        if (!attackable.isDead()) {
            attackable.overhitEnabled(false);
        }
    }

    private static void hurt(Npc npc, double amount, Creature attacker, Manner manner) {
        if (npc.isDead() || !Hostility.takesDamage(npc)) {
            return;
        }
        if (attacker != null) {
            final Player player = playerBehind(attacker);
            if (player != null) {
                Duels.interrupt(player);
            }
            npc.addAttackerToAttackByList(attacker);
        }
        lose(npc, amount, attacker, manner);
    }

    private static void hurt(Summon summon, double amount, Creature attacker, Manner manner) {
        if ((attacker == null) || summon.isDead()) {
            return;
        }
        final Player player = playerBehind(attacker);
        if ((player != null) && ((summon.getOwner() == null) || !Duels.areInOneDuel(summon.getOwner(), player))) {
            Duels.interrupt(player);
        }
        lose(summon, amount - shareOfTheCompanion(summon, amount, attacker), attacker, manner);
    }

    private static void hurt(Door door, double amount, Creature attacker) {
        if (door.isDead() || isForbidden(attacker)) {
            return;
        }
        if (amount > 0) {
            Health.giveHp(door, -amount);
        }
        if (door.vitals().hp() < ALIVE) {
            door.destroy();
        }
    }

    /** Of every creature but a player. */
    private static void lose(Creature target, double amount, Creature attacker, Manner manner) {
        if (target.isDead() || (target.isInvul() && manner.isABlow()) || isForbidden(attacker)) {
            return;
        }
        if (manner.isABlow()) {
            target.stopEffectsOnDamage(manner.wakes);
            maybeEndTheStun(target);
        }
        if (amount > 0) {
            Health.giveHp(target, -amount);
        }
        if ((target.vitals().hp() < ALIVE) && !Unkillable.isUnkillable(target)) {
            target.abortAttack();
            target.abortCast();
            target.doDie(attacker);
        }
    }

    private static void maybeEndTheStun(Creature target) {
        if (target.isStunned() && (ClockBridge.random().nextInt(10) == 0)) {
            target.stopStunning(true);
        }
    }

    private static void hurt(Player player, double amount, Creature attacker, Manner manner) {
        if (player.isDead() || isSafeInItsStore(player) || (player.isInvul() && manner.isABlow())) {
            return;
        }
        if (!manner.price) {
            disturb(player, manner);
        }

        double left = amount;
        if ((attacker != null) && (attacker != player)) {
            if (isForbidden(attacker) || isOutOfItsDuel(player, attacker)) {
                return;
            }
            final int ofTheServitor = shareOfTheServitor(player, left, attacker);
            left -= ofTheServitor;
            int told = (int) left;
            left = pastTheArcaneShield(player, left);
            if (left == ABSORBED) {
                return;
            }
            final int ofTheCompanion = shareOfTheCompanion(player, left, attacker);
            if (ofTheCompanion > 0) {
                left -= ofTheCompanion;
                told = (int) left;
            }
            if (!manner.pastCp && isOfAPlayer(attacker)) {
                left = pastTheCp(player, left);
            }
            if (!manner.overTime) {
                tellOfTheDamage(player, told, ofTheServitor, attacker);
            }
        }

        if (left > 0) {
            loseOrBeDefeated(player, left, attacker);
        }
        if ((player.vitals().hp() < ALIVE) && !manner.price) {
            fall(player, attacker);
        }
    }

    private static boolean isSafeInItsStore(Player player) {
        return OfflineTradeConfig.OFFLINE_MODE_NO_DAMAGE
                && (player.getClient() != null)
                && player.getClient().isDetached()
                && OfflineTraderTable.isStoreKept(PrivateStores.kindOf(player));
    }

    private static void disturb(Player player, Manner manner) {
        player.stopEffectsOnDamage(manner.wakes);
        if (PrivateStores.isOpen(player)) {
            PrivateStores.close(player);
            player.broadcastUserInfo();
        } else if (Seats.isSitting(player)) {
            Postures.standUp(player);
        }
        if (!manner.overTime) {
            maybeEndTheStun(player);
        }
    }

    /** A duel that is decided takes no more blows, and one from outside ends it. */
    private static boolean isOutOfItsDuel(Player player, Creature attacker) {
        final Player opponent = playerBehind(attacker);
        if ((opponent == null) || !Duels.isInDuel(player)) {
            return false;
        }
        if (Duels.isDefeated(player) || Duels.isWinner(player)) {
            return true;
        }
        if (!Duels.areInOneDuel(opponent, player)) {
            Duels.interrupt(player);
        }
        return false;
    }

    /** It does not die of it. */
    private static int shareOfTheServitor(Player player, double amount, Creature attacker) {
        final Summon servitor = player.getSummon();
        if (!player.hasServitor() || !LocationUtil.checkIfInRange(SHARING_RANGE, player, servitor, true)) {
            return 0;
        }
        final int share =
                Math.min((int) servitor.getCurrentHp() - 1, percentOf(amount, player, Stat.TRANSFER_DAMAGE_PERCENT));
        if (share <= 0) {
            return 0;
        }
        strike(servitor, share, attacker, null);
        return share;
    }

    /** What the mana does not take, {@link #ABSORBED} when it takes all. */
    private static double pastTheArcaneShield(Player player, double amount) {
        final int past = percentOf(amount, player, Stat.MANA_SHIELD_PERCENT);
        if (past <= 0) {
            return amount;
        }
        final int ofMana = (int) (amount - past);
        if (ofMana > player.getCurrentMp()) {
            player.tell(MessageKey.MP_BECAME_0_AND_THE_ARCANE_SHIELD_IS_DISAPPEARING);
            player.stopSkillEffects(SkillFinishType.REMOVED, ARCANE_SHIELD);
            final double left = ofMana - player.getCurrentMp();
            Health.setMp(player, 0);
            return left;
        }
        player.reduceCurrentMp(ofMana);
        player.tell(MessageShown.builder(MessageKey.ARCANE_SHIELD_DECREASED_YOUR_MP_BY_S1_INSTEAD_OF_HP)
                .number(ofMana)
                .build());
        return ABSORBED;
    }

    /**
     * Of the one who has taken the target under its shield. It does not die of it, its CP go first against players, and what is
     * left of its share is divided by those of its party who stand near it.
     */
    private static int shareOfTheCompanion(Playable target, double amount, Creature attacker) {
        final Player companion = target.getTransferingDamageTo();
        // One that has come back into the game is another object, equal to this one for the party.
        if ((companion == null)
                || (companion == target)
                || !companion.isSpawned()
                || companion.isDead()
                || !LocationUtil.checkIfInRange(SHARING_RANGE, target, companion, true)) {
            return 0;
        }
        final Party party = target.getParty();
        if (party == null ? companion != target.controller() : !party.containsPlayer(companion)) {
            return 0;
        }
        int share =
                Math.min((int) companion.getCurrentHp() - 1, percentOf(amount, target, Stat.TRANSFER_DAMAGE_TO_PLAYER));
        if (share <= 0) {
            return 0;
        }
        final int sharing = party == null ? 1 : othersNear(companion);
        if (isOfAPlayer(attacker) && (companion.getCurrentCp() > 0)) {
            final double cp = companion.getCurrentCp();
            if (cp > share) {
                Health.giveCp(companion, -share);
            } else {
                share = (int) (share - cp);
                Health.giveCp(companion, -(int) cp);
            }
        }
        if (sharing == 0) {
            return 0;
        }
        strike(companion, share / sharing, attacker, null);
        return share;
    }

    private static int othersNear(Player companion) {
        int near = 0;
        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            companion.getParty().collectMembers(members);
            for (Player member : members) {
                if ((member != companion) && LocationUtil.checkIfInRange(SHARING_RANGE, member, companion, false)) {
                    near++;
                }
            }
        }
        return near;
    }

    private static int percentOf(double amount, Creature target, Stat share) {
        return ((int) amount * (int) target.calcStat(share, 0, null, null)) / 100;
    }

    private static double pastTheCp(Player player, double amount) {
        final double cp = player.vitals().cp();
        Health.giveCp(player, -amount);
        return Math.max(0, amount - cp);
    }

    private static void tellOfTheDamage(Player player, int told, int ofTheServitor, Creature attacker) {
        if (told <= 0) {
            return;
        }
        player.tell(MessageShown.builder(MessageKey.C1_HAS_RECEIVED_S3_DAMAGE_FROM_C2)
                .text(player.getName())
                .text(attacker.getName())
                .number(told)
                .build());
        final Player opponent = playerBehind(attacker);
        if ((ofTheServitor > 0) && (opponent != null)) {
            opponent.tell(MessageShown.builder(
                            MessageKey.YOU_HAVE_DEALT_S1_DAMAGE_TO_YOUR_TARGET_AND_S2_DAMAGE_TO_THE_SERVITOR)
                    .number(told)
                    .number(ofTheServitor)
                    .build());
        }
    }

    /** Nobody dies in a duel. */
    private static void loseOrBeDefeated(Player player, double amount, Creature attacker) {
        if ((amount < player.vitals().hp()) || !Duels.isInDuel(player)) {
            Health.giveHp(player, -amount);
            return;
        }
        Cooldowns.turnSkillsOff(player);
        player.getStatus().stopHpMpRegeneration();
        if (attacker != null) {
            attacker.getAI().setIntentionActive();
            attacker.tell(ActionCancelled.INSTANCE);
            attacker.setTarget(null);
            attacker.abortAttack();
        }
        DuelManager.getInstance().onPlayerDefeat(player);
        Health.setHp(player, 1);
    }

    private static void fall(Player player, Creature attacker) {
        player.abortAttack();
        player.abortCast();
        if (!OlympiadMatches.isInArena(player)) {
            player.doDie(attacker);
            return;
        }
        player.getStatus().stopHpMpRegeneration();
        player.vitals().setDead(true);
        player.setIsPendingRevive(true);
        if (player.hasSummon()) {
            player.getSummon().getAI().setIntentionIdle();
        }
    }
}
