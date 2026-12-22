/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.minigame.model.RaceBet;

/** The monster race ticket a player fills in before buying it: first the lane, then the price. */
public final class RaceBets {
    private RaceBets() {}

    public static void takeBlankTicket(Player player) {
        RaceBet.KEY.detach(player);
    }

    /** A price chosen before stays. */
    public static void chooseLane(Player player, int lane) {
        final RaceBet bet = RaceBet.KEY.get(player);
        RaceBet.KEY.attach(player, new RaceBet(lane, bet == null ? 0 : bet.price()));
    }

    /** The lane is chosen. */
    public static void choosePrice(Player player, int price) {
        RaceBet.KEY.attach(player, new RaceBet(laneOf(player), price));
    }

    public static boolean isLaneChosen(Player player) {
        return RaceBet.KEY.get(player) != null;
    }

    public static boolean isFilledIn(Player player) {
        final RaceBet bet = RaceBet.KEY.get(player);
        return (bet != null) && (bet.price() != 0);
    }

    /** The lane is chosen. */
    public static int laneOf(Player player) {
        return RaceBet.KEY.get(player).lane();
    }

    /** The ticket is filled in. */
    public static int priceOf(Player player) {
        return RaceBet.KEY.get(player).price();
    }
}
