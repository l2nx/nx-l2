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
import app.l2nx.highfive.clock.GameTime;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.custom.FakePlayersConfig;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.ShotType;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureAttacked;
import app.l2nx.highfive.mechanics.events.returns.TerminateReturn;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.message.Gauge;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.GaugeShown;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.pvp.PvpSettings;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.combat.Hostility;
import java.util.concurrent.TimeUnit;

/** When a creature may strike with its weapon, and what a swing starts. */
public final class Attacks {
    private static final ComponentKey<Timing> TIMING = ComponentKey.of(Timing.class);
    private static final int NEXT_TRY_MILLIS = 1_000;

    private Attacks() {}

    /** Attached at the first attack: most monsters are never fought. */
    private static final class Timing {
        /** A listener of the attack may order the next one. */
        private boolean starting;

        private long swingEndsAt;
        private int reloadedAtTick;
        /** The next try waits already. Each would order one more, and without MP they would never end. */
        private boolean triesAgain;
    }

    public static void start(Creature attacker, Damageable target) {
        final Timing timing = timingOf(attacker);
        if (timing.starting) {
            return;
        }
        timing.starting = true;
        try {
            if (mayStrike(attacker, target)) {
                strike(attacker, target, timing);
            }
        } finally {
            timing.starting = false;
        }
    }

    public static boolean isAttacking(Creature creature) {
        return swingEndsAt(creature) > ClockBridge.gameMillis();
    }

    /** In game milliseconds, {@code 0} for who has never attacked. */
    public static long swingEndsAt(Creature creature) {
        final Timing timing = TIMING.get(creature);
        return timing == null ? 0 : timing.swingEndsAt;
    }

    /** The game tick from which a bow or a crossbow may shoot again, {@code 0} for who has never shot. */
    public static int reloadedAtTick(Creature creature) {
        final Timing timing = TIMING.get(creature);
        return timing == null ? 0 : timing.reloadedAtTick;
    }

    private static Timing timingOf(Creature creature) {
        Timing timing = TIMING.get(creature);
        if (timing == null) {
            timing = new Timing();
            TIMING.attach(creature, timing);
        }
        return timing;
    }

    private static boolean mayStrike(Creature attacker, Damageable target) {
        if ((target == null) || attacker.isAttackDisabled() || !target.isTargetable()) {
            return false;
        }
        // The blow would be lost before the client has loaded the place, and the arrow with it.
        if (attacker.isTeleporting()) {
            return standDown(attacker);
        }
        if (isRefusedByAScript(attacker, target) || isOutOfReach(attacker, target)) {
            return standDown(attacker);
        }
        if (attacker.isPlayer()
                && Shapes.isTransformed(attacker)
                && !Shapes.of(attacker).canAttack()) {
            attacker.tell(ActionCancelled.INSTANCE);
            return false;
        }
        if (!hasAWeaponToAttackWith(attacker) || !isAllowedByTheRules(attacker, target)) {
            return false;
        }

        attacker.stopEffectsOnAction();
        if (!Geo.canSee(attacker, target)) {
            attacker.tell(MessageKey.CANNOT_SEE_TARGET);
            return standDown(attacker);
        }
        return true;
    }

    private static boolean isRefusedByAScript(Creature attacker, Damageable target) {
        if (!EventDispatcher.getInstance().hasListener(EventType.ON_CREATURE_ATTACKED, target)) {
            return false;
        }
        final TerminateReturn answer = EventDispatcher.getInstance()
                .notifyEvent(
                        OnCreatureAttacked.builder()
                                .attacker(attacker)
                                .target(target)
                                .build(),
                        target,
                        TerminateReturn.class);
        return (answer != null) && answer.terminate();
    }

    private static boolean isOutOfReach(Creature attacker, Damageable target) {
        return (attacker.isNpc() && target.isAlikeDead())
                || !attacker.isInSurroundingRegion(target)
                || (attacker.isPlayer() && target.isDead());
    }

    private static boolean hasAWeaponToAttackWith(Creature attacker) {
        final Weapon weapon = attacker.getActiveWeaponItem();
        if ((weapon == null) || weapon.isAttackWeapon() || attacker.isGM()) {
            return true;
        }
        attacker.tell(
                weapon.getItemType() == WeaponType.FISHINGROD
                        ? MessageKey
                                .YOU_LOOK_ODDLY_AT_THE_FISHING_POLE_IN_DISBELIEF_AND_REALIZE_THAT_YOU_CAN_T_ATTACK_ANYTHING_WITH_THIS
                        : MessageKey.THAT_WEAPON_CANNOT_PERFORM_ANY_ATTACKS);
        attacker.tell(ActionCancelled.INSTANCE);
        return false;
    }

    private static boolean isAllowedByTheRules(Creature attacker, Damageable target) {
        final Player player = attacker.controller();
        if (player == null) {
            return !attacker.isInsidePeaceZone(attacker, target) || standDown(attacker);
        }
        if (Observers.isObserver(player)) {
            attacker.tell(MessageKey.OBSERVERS_CANNOT_PARTICIPATE);
            attacker.tell(ActionCancelled.INSTANCE);
            return false;
        }
        if (Hostility.areSiegeAllies(player, target)) {
            attacker.tell(
                    TerritoryWarManager.getInstance().isTWInProgress()
                            ? MessageKey.YOU_CANNOT_FORCE_ATTACK_A_MEMBER_OF_THE_SAME_TERRITORY
                            : MessageKey.FORCE_ATTACK_IS_IMPOSSIBLE_AGAINST_A_TEMPORARY_ALLIED_MEMBER_DURING_A_SIEGE);
            attacker.tell(ActionCancelled.INSTANCE);
            return false;
        }
        // Asked of the target: whether a red one is safe there depends on its own karma.
        final boolean isPeaceful = ((target instanceof Creature creature) && creature.isInsidePeaceZone(player))
                || (attacker.isSummon()
                        && attacker.isInsidePeaceZone(attacker, target)
                        && !player.getAccessLevel().allowPeaceAttack());
        return !isPeaceful || standDown(attacker);
    }

    /** Always {@code false}: the attack does not begin, and the attacker stops wanting it. */
    private static boolean standDown(Creature attacker) {
        attacker.getAI().setIntentionActive();
        attacker.tell(ActionCancelled.INSTANCE);
        return false;
    }

    private static void strike(Creature attacker, Damageable target, Timing timing) {
        if (attacker.isMoving()) {
            attacker.stopMove(attacker.getLocation());
        }
        final Weapon weapon = attacker.getActiveWeaponItem();
        final double speed = attacker.getStat().getPAtkSpd();
        final int millis = millisOfASwing(speed);
        final int reload = reloadOf(attacker, weapon, speed);
        final Swing swing = new Swing(attacker, target, shotGradeOf(attacker, weapon));
        attacker.setHeading(LocationUtil.calculateHeadingFrom(attacker, target));

        final long now = ClockBridge.gameMillis();
        switch (attacker.getAttackType()) {
            case BOW, CROSSBOW -> {
                if (!prepareShot(attacker, weapon, timing)) {
                    return;
                }
                timing.swingEndsAt = now + (millis / 2) + (reload / 2);
                shoot(swing, attacker, millis, reload);
                timing.reloadedAtTick = GameTime.ticks() + ((millis + reload) / GameTime.MILLIS_IN_TICK);
            }
            case POLE -> {
                timing.swingEndsAt = now + millis;
                swing.strikeAround(millis / 2);
            }
            case FIST -> {
                timing.swingEndsAt = now + millis;
                if (attacker.isPlayer()) {
                    swing.strikeTwice(millis / 2);
                } else {
                    swing.strike(millis / 2);
                }
            }
            case DUAL, DUALFIST, DUALDAGGER -> {
                timing.swingEndsAt = now + millis;
                swing.strikeTwice(millis / 2);
            }
            default -> {
                timing.swingEndsAt = now + millis;
                swing.strike(millis / 2);
            }
        }

        flag(attacker, target);
        if (swing.hits()) {
            attacker.setChargedShot(ShotType.SOULSHOTS, false);
            takeCpWithACursedWeapon(attacker, target);
        } else {
            attacker.abortAttack();
        }
        Replication.attacked(attacker, target);
        Replication.emit(attacker, swing.shown());
        WorldPartition.loop()
                .schedule(() -> attacker.getAI().notifyActionReadyToAct(), millis + reload, TimeUnit.MILLISECONDS);
    }

    private static Integer shotGradeOf(Creature attacker, Weapon weapon) {
        if (!attacker.isChargedShot(ShotType.SOULSHOTS)) {
            return null;
        }
        return weapon == null ? 0 : weapon.getCrystalTypePlus().getLevel();
    }

    public static int millisOfASwing(double speed) {
        return (int) (500_000 / speed);
    }

    private static int reloadOf(Creature attacker, Weapon weapon, double speed) {
        if (Shapes.isTransformed(attacker)) {
            final WeaponType type = attacker.getAttackType();
            if ((type == WeaponType.BOW) || (type == WeaponType.CROSSBOW)) {
                final int delay = type == WeaponType.BOW ? 1_500 : 1_200;
                return (int) ((delay * 333 * attacker.getStat().getWeaponReuseModifier(null)) / speed);
            }
        }
        return weapon == null ? 0 : (int) ((weapon.getReuseDelay() * 333) / speed);
    }

    /** Takes the ammunition into the hand and the MP; {@code false} when the shot cannot be made now. */
    private static boolean prepareShot(Creature attacker, Weapon weapon, Timing timing) {
        if (Shapes.isTransformed(attacker)) {
            return true;
        }
        if (!(attacker instanceof Player player)) {
            return !attacker.isNpc() || (timing.reloadedAtTick <= GameTime.ticks());
        }
        if ((weapon == null) || !weapon.isRange()) {
            return false;
        }
        if (!Ammunition.takeInHand(player, weapon)) {
            attacker.getAI().setIntentionIdle();
            attacker.tell(ActionCancelled.INSTANCE);
            attacker.tell(weapon.isBow() ? MessageKey.YOU_HAVE_RUN_OUT_OF_ARROWS : MessageKey.NOT_ENOUGH_BOLTS);
            return false;
        }
        if (timing.reloadedAtTick > GameTime.ticks()) {
            tryAgainLater(attacker, timing);
            return false;
        }
        final int mp = mpOfAShot(attacker, weapon);
        if (attacker.getCurrentMp() < mp) {
            attacker.tell(MessageKey.NOT_ENOUGH_MP);
            tryAgainLater(attacker, timing);
            return false;
        }
        if (mp > 0) {
            attacker.getStatus().reduceMp(mp);
        }
        return true;
    }

    private static int mpOfAShot(Creature attacker, Weapon weapon) {
        final boolean reduced = (weapon.getReducedMpConsume() > 0)
                && (ClockBridge.random().nextInt(100) < weapon.getReducedMpConsumeChance());
        return (int) attacker.calcStat(
                Stat.BOW_MP_CONSUME_RATE, reduced ? weapon.getReducedMpConsume() : weapon.getMpConsume(), null, null);
    }

    private static void tryAgainLater(Creature attacker, Timing timing) {
        if (!timing.triesAgain) {
            timing.triesAgain = true;
            WorldPartition.loop()
                    .schedule(
                            () -> {
                                timing.triesAgain = false;
                                attacker.getAI().notifyActionReadyToAct();
                            },
                            NEXT_TRY_MILLIS,
                            TimeUnit.MILLISECONDS);
        }
        attacker.tell(ActionCancelled.INSTANCE);
    }

    private static void shoot(Swing swing, Creature attacker, int millis, int reload) {
        final boolean bolt = attacker.getAttackType() == WeaponType.CROSSBOW;
        swing.shoot(bolt, millis);
        if (attacker instanceof Player player) {
            if (bolt) {
                player.tell(MessageKey.YOUR_CROSSBOW_IS_PREPARING_TO_FIRE);
            }
            player.tell(GaugeShown.full(player, Gauge.RELOAD, millis + reload));
        }
    }

    /** What the rules of PvP make of the attack, for the attacker and for the master of a summon. */
    private static void flag(Creature attacker, Damageable target) {
        if (attacker.isFakePlayer()
                && !FakePlayersConfig.FAKE_PLAYER_AUTO_ATTACKABLE
                && (target.isPlayable() || target.isFakePlayer())) {
            final Npc npc = attacker.asNpc();
            if (!npc.isScriptValue(1)) {
                npc.setScriptValue(1);
                npc.broadcastInfo();
                ScriptManager.getInstance().getScript("PvpFlaggingStopTask").notifyEvent("FLAG_CHECK", npc, null);
            }
        }

        final Player player = attacker.controller();
        if ((player == null) || player.isInsideZone(ZoneId.PVP) || (player == target)) {
            return;
        }
        AttackStanceTaskManager.getInstance().addAttackStanceTask(player);
        if (player.getSummon() == target) {
            return;
        }
        if (!(target instanceof Creature enemy)) {
            return;
        }
        final PvpSettings.Flag flag = GameSettings.PVP.get().flag();
        if ((enemy.isRaid() && flag.atRaids()) || (enemy.isChampion() && flag.atChampions())) {
            PvpFlag.raise(player);
        } else {
            PvpFlag.raiseAgainst(player, enemy);
        }
    }

    private static void takeCpWithACursedWeapon(Creature attacker, Damageable target) {
        final Player player = attacker.controller();
        if ((player == null) || !(target instanceof Player enemy)) {
            return;
        }
        if (CursedHolders.isHolder(player) ? !enemy.isInvul() : Ranks.isHero(player) && CursedHolders.isHolder(enemy)) {
            Health.setCp(enemy, 0);
        }
    }
}
