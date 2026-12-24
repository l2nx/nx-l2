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
package app.l2nx.highfive.mechanics.olympiad;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Postures;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyMessageType;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.olympiad.view.OlympiadModeChanged;
import app.l2nx.highfive.olympiad.view.OlympiadModeChanged.Mode;
import app.l2nx.highfive.skill.Cubics;

/** Takes a player to the arena of a match they want to watch, and back. */
public final class Spectators {
    private Spectators() {}

    public static void enter(Player player, Location loc, int id, int instanceId) {
        if (player.hasSummon()) {
            player.getSummon().unSummon(player);
        }

        player.getEffectList().stopSkillEffects(SkillFinishType.REMOVED, AbnormalType.HIDE);
        Cubics.dropAll(player);

        final Party party = player.getParty();
        if (party != null) {
            party.removePartyMember(player, PartyMessageType.EXPELLED);
        }

        OlympiadMatches.take(player, id);
        if (Seats.isSitting(player)) {
            Postures.standUp(player);
        }

        // From one arena to another: the place to come back to stays.
        if (!Observers.isObserver(player)) {
            Observers.begin(player);
        }

        player.setTarget(null);
        player.setInvul(true);
        player.setInvisible(true);
        player.teleToLocation(loc, instanceId, 0);
        player.tell(new OlympiadModeChanged(Mode.WATCHES));
        player.broadcastUserInfo();
    }

    public static void leave(Player player) {
        if (OlympiadMatches.idOf(player) == OlympiadMatches.NONE) {
            return;
        }

        OlympiadMatches.leave(player);
        final Location place = Observers.placeOf(player);
        Observers.end(player);
        player.setTarget(null);
        player.tell(new OlympiadModeChanged(Mode.OUTSIDE));
        player.setInstanceId(0);
        player.teleToLocation(place, true);
        if (!player.isGM()) {
            player.setInvisible(false);
            player.setInvul(false);
        }

        if (player.hasAI()) {
            player.getAI().setIntentionIdle();
        }

        player.broadcastUserInfo();
    }
}
