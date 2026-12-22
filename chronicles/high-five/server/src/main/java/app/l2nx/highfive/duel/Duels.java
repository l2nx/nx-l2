/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.duel;

import app.l2nx.highfive.duel.model.DuelAgreed;
import app.l2nx.highfive.duel.model.Duelist;
import app.l2nx.highfive.duel.model.Duelist.Stage;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.zone.ZoneId;

/** The part of a player in a duel. The duel itself keeps its two sides. */
public final class Duels {
    private Duels() {}

    public static boolean isInDuel(Creature creature) {
        return Duelist.KEY.get(creature) != null;
    }

    public static boolean areInOneDuel(Creature one, Creature other) {
        final Duelist first = Duelist.KEY.get(one);
        // Asked per target of an area skill: hardly anybody is in a duel, and then the second look is spared.
        if (first == null) {
            return false;
        }
        final Duelist second = Duelist.KEY.get(other);
        return (second != null) && (first.duel() == second.duel());
    }

    /** The player is in a duel. */
    public static int duelOf(Player player) {
        return Duelist.KEY.get(player).duel();
    }

    /** Neither defeated nor a winner yet, and nobody has interfered. */
    public static boolean isFighting(Player player) {
        return isAt(player, Stage.FIGHTING);
    }

    public static boolean isDefeated(Player player) {
        return isAt(player, Stage.DEFEATED);
    }

    public static boolean isWinner(Player player) {
        return isAt(player, Stage.WINNER);
    }

    public static boolean isInterrupted(Player player) {
        return isAt(player, Stage.INTERRUPTED);
    }

    /** In a duel or waiting for the start of one. */
    public static boolean isEngaged(Player player) {
        return isInDuel(player) || (DuelAgreed.KEY.get(player) != null);
    }

    public static void agree(Player player) {
        DuelAgreed.KEY.attach(player, new DuelAgreed());
    }

    public static void begin(Player player, int duel) {
        DuelAgreed.KEY.detach(player);
        change(player, new Duelist(duel, Stage.FIGHTING));
    }

    public static void defeat(Player player) {
        moveTo(player, Stage.DEFEATED);
    }

    public static void win(Player player) {
        moveTo(player, Stage.WINNER);
    }

    public static void interrupt(Player player) {
        moveTo(player, Stage.INTERRUPTED);
    }

    /** The duel lets the player go, before its start too. A player who fights in another duel stays in that one. */
    public static void end(Player player, int duel) {
        DuelAgreed.KEY.detach(player);
        if (!isInDuel(player) || (duelOf(player) != duel)) {
            return;
        }
        // A defeated duelist stands frozen.
        if (isDefeated(player)) {
            player.enableAllSkills();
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
        if (player.getPrivateStoreType() != PrivateStoreType.NONE) {
            return DuelRefusal.IN_A_PRIVATE_STORE;
        }
        if (player.isMounted() || player.isInBoat()) {
            return DuelRefusal.RIDING;
        }
        if (player.isFishing()) {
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

    private static boolean isAt(Player player, Stage stage) {
        final Duelist duelist = Duelist.KEY.get(player);
        return (duelist != null) && (duelist.stage() == stage);
    }

    private static void moveTo(Player player, Stage stage) {
        if (isInDuel(player)) {
            change(player, new Duelist(duelOf(player), stage));
        }
    }

    // The only place that changes what hostility asks about a duel.
    private static void change(Player player, Duelist duelist) {
        if (duelist == null) {
            Duelist.KEY.detach(player);
        } else {
            Duelist.KEY.attach(player, duelist);
        }
    }
}
