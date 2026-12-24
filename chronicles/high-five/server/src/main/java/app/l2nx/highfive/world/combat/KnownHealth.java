/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.combat;

import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.olympiad.OlympiadMatches;

public final class KnownHealth {
    private KnownHealth() {}

    /** Whether the player may learn the HP of the other as a number: these have windows that show it to them. */
    public static boolean isKnownTo(Player player, Player other) {
        return (player == other)
                || player.isGM()
                || (player.isInParty() && player.getParty().containsPlayer(other))
                || Duels.areInOneDuel(player, other)
                || (OlympiadMatches.isInArena(player)
                        && OlympiadMatches.isInArena(other)
                        && (OlympiadMatches.idOf(player) == OlympiadMatches.idOf(other)));
    }
}
