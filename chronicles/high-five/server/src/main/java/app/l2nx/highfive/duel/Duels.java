/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.duel;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.holders.player.Duel;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.managers.DuelManager;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.trade.PrivateStores;

/** The part of a player in a duel. The duel itself keeps its two sides. */
public final class Duels {
    private static final ComponentKey<DuelAgreed> DUEL_AGREED = ComponentKey.of(DuelAgreed.class);
    private static final ComponentKey<Duelist> DUELIST = ComponentKey.of(Duelist.class);

    private Duels() {}

    public static boolean isInDuel(Creature creature) {
        return DUELIST.get(creature) != null;
    }

    public static boolean areInOneDuel(Creature one, Creature other) {
        final Duelist first = DUELIST.get(one);
        // Asked per target of an area skill: hardly anybody is in a duel, and then the second look is spared.
        if (first == null) {
            return false;
        }
        final Duelist second = DUELIST.get(other);
        return (second != null) && (first.duel() == second.duel());
    }

    /** The player is in a duel. */
    public static int duelOf(Player player) {
        return DUELIST.require(player).duel();
    }

    /** Neither defeated nor a winner yet, and nobody has interfered. */
    public static boolean isFighting(Player player) {
        return isAt(player, Duelist.Stage.FIGHTING);
    }

    public static boolean isDefeated(Player player) {
        return isAt(player, Duelist.Stage.DEFEATED);
    }

    public static boolean isWinner(Player player) {
        return isAt(player, Duelist.Stage.WINNER);
    }

    public static boolean isInterrupted(Player player) {
        return isAt(player, Duelist.Stage.INTERRUPTED);
    }

    /** In a duel or waiting for the start of one. */
    public static boolean isEngaged(Player player) {
        return isInDuel(player) || (DUEL_AGREED.get(player) != null);
    }

    public static void agree(Player player) {
        DUEL_AGREED.attach(player, new DuelAgreed());
    }

    public static void begin(Player player, int duel) {
        DUEL_AGREED.detach(player);
        Exchanges.cancel(player);
        change(player, new Duelist(duel, Duelist.Stage.FIGHTING));
    }

    public static void defeat(Player player) {
        moveTo(player, Duelist.Stage.DEFEATED);
    }

    public static void win(Player player) {
        moveTo(player, Duelist.Stage.WINNER);
    }

    public static void interrupt(Player player) {
        moveTo(player, Duelist.Stage.INTERRUPTED);
    }

    /** The duel lets the player go, before its start too. A player who fights in another duel stays in that one. */
    public static void end(Player player, int duel) {
        DUEL_AGREED.detach(player);
        if (!isInDuel(player) || (duelOf(player) != duel)) {
            return;
        }
        // A defeated duelist stands frozen.
        if (isDefeated(player)) {
            Cooldowns.turnSkillsOn(player);
            player.getStatus().startHpMpRegeneration();
        }
        change(player, null);
    }

    /** @return {@code null} when the player can be challenged */
    public static DuelRefusal refusalOf(Player player) {
        if (player.isInCombat() || player.isJailed()) {
            return DuelRefusal.IN_BATTLE;
        }
        if (player.isAlikeDead()
                || (player.getCurrentHp() < (player.getMaxHp() / 2))
                || (player.getCurrentMp() < (player.getMaxMp() / 2))) {
            return DuelRefusal.HP_OR_MP_BELOW_HALF;
        }
        if (isEngaged(player)) {
            return DuelRefusal.ALREADY_IN_A_DUEL;
        }
        if (player.isInOlympiadMode()) {
            return DuelRefusal.IN_THE_OLYMPIAD;
        }
        if (player.isCursedWeaponEquipped()) {
            return DuelRefusal.HOLDS_A_CURSED_WEAPON;
        }
        if (PrivateStores.isOpen(player)) {
            return DuelRefusal.IN_A_PRIVATE_STORE;
        }
        if (player.isMounted() || Vehicle.isOnBoat(player)) {
            return DuelRefusal.RIDING;
        }
        if (Angling.isFishing(player)) {
            return DuelRefusal.FISHING;
        }
        if (player.isInsideZone(ZoneId.PVP)
                || player.isInsideZone(ZoneId.PEACE)
                || player.isInsideZone(ZoneId.SIEGE)
                || player.isInsideZone(ZoneId.NO_PVP)) {
            return DuelRefusal.PROHIBITED_AREA;
        }
        return null;
    }

    private static boolean isAt(Player player, Duelist.Stage stage) {
        final Duelist duelist = DUELIST.get(player);
        return (duelist != null) && (duelist.stage() == stage);
    }

    private static void moveTo(Player player, Duelist.Stage stage) {
        if (isInDuel(player)) {
            change(player, new Duelist(duelOf(player), stage));
        }
    }

    // The only place that changes what hostility asks about a duel.
    private static void change(Player player, Duelist duelist) {
        final Duelist before = DUELIST.get(player);
        final Duel duel = DuelManager.getInstance().getDuel((duelist == null ? before : duelist).duel());
        if (duel != null) {
            duel.tellRelations();
        }
        if (duelist == null) {
            DUELIST.detach(player);
        } else {
            DUELIST.attach(player, duelist);
        }
    }

    /** The player waits for the start of a duel both sides have agreed to. */
    private record DuelAgreed() {}

    /** The player is in a duel, from the first blow allowed until the duel lets the player go. */
    private record Duelist(int duel, Stage stage) {
        public enum Stage {
            FIGHTING,
            DEFEATED,
            WINNER,
            /** Somebody or something from outside the duel took part in the fight. */
            INTERRUPTED
        }
    }

    /** Why a player cannot be challenged to a duel. */
    public enum DuelRefusal {
        IN_BATTLE,
        HP_OR_MP_BELOW_HALF,
        ALREADY_IN_A_DUEL,
        IN_THE_OLYMPIAD,
        HOLDS_A_CURSED_WEAPON,
        IN_A_PRIVATE_STORE,
        RIDING,
        FISHING,
        PROHIBITED_AREA
    }
}
