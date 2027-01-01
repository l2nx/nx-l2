/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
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
package app.l2nx.highfive.scripts.custom.events;

import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.managers.HandysBlockCheckerManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.shape.Shapes;
import java.util.Set;

/** Who may sign up for Deathmatch, Team vs Team and Capture the Flag. */
public final class EventEntry {
    private static final int HIGHEST_LEVEL = 200;
    private static final int MOST_PLAYERS = 24; // Scoreboard has 25 slots

    private EventEntry() {}

    /** Tells the player why not. */
    public static boolean canRegister(Player player, Set<Player> registered, int lowestLevel) {
        if (registered.contains(player)) {
            player.tell(ScriptText.EVENT_REGISTERED);
            return false;
        }

        if (player.getLevel() < lowestLevel) {
            player.tell(ScriptText.EVENT_LEVEL_TOO_LOW);
            return false;
        }

        if (player.getLevel() > HIGHEST_LEVEL) {
            player.tell(ScriptText.EVENT_LEVEL_TOO_HIGH);
            return false;
        }

        if (EventPlayers.isRegistered(player)
                || HandysBlockCheckerManager.getInstance().isRegistered(player)
                || ((player.getParty() != null) && (player.getParty().getUCState() != null))) {
            player.tell(ScriptText.EVENT_OTHER_REGISTERED);
            return false;
        }

        if (registered.size() >= MOST_PLAYERS) {
            player.tell(ScriptText.EVENT_FULL);
            return false;
        }

        if (player.isFlyingMounted()) {
            player.tell(ScriptText.EVENT_FLYING);
            return false;
        }

        if (Shapes.isTransformed(player)) {
            player.tell(ScriptText.EVENT_TRANSFORMED);
            return false;
        }

        if (!player.isInventoryUnder80(false)) {
            player.tell(ScriptText.EVENT_INVENTORY_SLOTS);
            player.tell(ScriptText.EVENT_REMOVE_ITEMS);
            return false;
        }

        if ((player.getWeightPenalty() != 0)) {
            player.tell(ScriptText.EVENT_INVENTORY_WEIGHT);
            player.tell(ScriptText.EVENT_REMOVE_ITEMS);
            return false;
        }

        if (CursedHolders.isHolder(player) || (Karma.of(player) > 0)) {
            player.tell(ScriptText.EVENT_CHAOTIC);
            return false;
        }

        if (Duels.isInDuel(player)) {
            player.tell(ScriptText.EVENT_IN_DUEL);
            return false;
        }

        if (OlympiadMatches.isInArena(player) || OlympiadManager.getInstance().isRegistered(player)) {
            player.tell(ScriptText.EVENT_IN_OLYMPIAD);
            return false;
        }

        if (player.isInInstance()) {
            player.tell(ScriptText.EVENT_IN_REFLECTION);
            return false;
        }

        if (player.isInsideZone(ZoneId.SIEGE)) {
            player.tell(ScriptText.EVENT_IN_SIEGE);
            return false;
        }

        if (Angling.isFishing(player)) {
            player.tell(ScriptText.EVENT_FISHING);
            return false;
        }

        return true;
    }
}
