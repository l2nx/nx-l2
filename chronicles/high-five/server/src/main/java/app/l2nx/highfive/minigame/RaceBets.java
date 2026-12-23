/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;

/** The monster race ticket a player fills in before buying it: first the lane, then the price. */
public final class RaceBets {
    private static final ComponentKey<RaceBet> RACE_BET = ComponentKey.of(RaceBet.class);

    private RaceBets() {}

    public static void takeBlankTicket(Player player) {
        RACE_BET.detach(player);
    }

    /** A price chosen before stays. */
    public static void chooseLane(Player player, int lane) {
        final RaceBet bet = RACE_BET.get(player);
        RACE_BET.attach(player, new RaceBet(lane, bet == null ? 0 : bet.price()));
    }

    /** The lane is chosen. */
    public static void choosePrice(Player player, int price) {
        RACE_BET.attach(player, new RaceBet(laneOf(player), price));
    }

    public static boolean isLaneChosen(Player player) {
        return RACE_BET.get(player) != null;
    }

    public static boolean isFilledIn(Player player) {
        final RaceBet bet = RACE_BET.get(player);
        return (bet != null) && (bet.price() != 0);
    }

    /** The lane is chosen. */
    public static int laneOf(Player player) {
        return RACE_BET.require(player).lane();
    }

    /** The ticket is filled in. */
    public static int priceOf(Player player) {
        return RACE_BET.require(player).price();
    }

    /**
     * The monster race ticket a player fills in before buying it.
     * @param price place in the price list of the race manager, from 1; 0 while not chosen
     */
    private record RaceBet(int lane, int price) {}
}
