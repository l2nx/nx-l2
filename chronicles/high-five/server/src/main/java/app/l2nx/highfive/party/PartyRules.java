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
package app.l2nx.highfive.party;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.playerevent.EventPlayers;

/** Who may be in one party. Asked for the invitation and again for the answer: much can happen between the two. */
public final class PartyRules {
    public static final ViewEvent FULL = MessageShown.of(MessageKey.THE_PARTY_IS_FULL);

    private static final int MOST_MEMBERS = 9;

    private PartyRules() {}

    /** @return {@code null} when the inviter may bring the player into their party, or begin one with them */
    public static ViewEvent refusal(Player inviter, Player invited) {
        if (invited == inviter) {
            return MessageShown.of(MessageKey.YOU_HAVE_INVITED_THE_WRONG_TARGET);
        }
        if (invited.isInOfflineMode() || inviter.isInOfflineMode()) {
            return ServerTextShown.of(ServerText.PLAYER_IN_OFFLINE_MODE);
        }
        if (inviter.isPartyBanned()) {
            return MessageShown.of(
                    MessageKey
                            .YOU_HAVE_BEEN_REPORTED_AS_AN_ILLEGAL_PROGRAM_USER_SO_PARTICIPATING_IN_A_PARTY_IS_NOT_ALLOWED);
        }
        if (invited.isPartyBanned()) {
            return about(MessageKey.C1_HAS_BEEN_REPORTED_AS_AN_ILLEGAL_PROGRAM_USER_AND_CANNOT_JOIN_A_PARTY, invited);
        }
        if (!invited.isVisibleFor(inviter)) {
            return MessageShown.of(MessageKey.THAT_IS_AN_INCORRECT_TARGET);
        }
        if (invited.isInParty()) {
            return about(MessageKey.C1_IS_A_MEMBER_OF_ANOTHER_PARTY_AND_CANNOT_BE_INVITED, invited);
        }
        if (CursedHolders.isHolder(invited) || CursedHolders.isHolder(inviter)) {
            return MessageShown.of(MessageKey.INVALID_TARGET);
        }
        if (invited.isJailed() || inviter.isJailed()) {
            return ServerTextShown.of(ServerText.CANNOT_INVITE_JAILED);
        }
        final ViewEvent inAGame = refusalInAGame(inviter, invited);
        return inAGame == null ? refusalOfTheParty(inviter) : inAGame;
    }

    private static ViewEvent refusalInAGame(Player inviter, Player invited) {
        if (EventPlayers.isRegistered(inviter) || EventPlayers.isRegistered(invited)) {
            if (!GeneralConfig.ALLOW_PARTY_IN_SAME_EVENT
                    || (inviter.getInstanceId() != invited.getInstanceId())
                    || !EventPlayers.isRegistered(inviter)
                    || !EventPlayers.isRegistered(invited)) {
                return ServerTextShown.of(ServerText.CANNOT_INVITE_EVENT_PARTICIPANT);
            }
            if (Teams.of(inviter) != Teams.of(invited)) {
                return ServerTextShown.of(ServerText.CANNOT_INVITE_OTHER_TEAM);
            }
        }
        if ((OlympiadMatches.isInArena(inviter) || OlympiadMatches.isInArena(invited))
                && ((OlympiadMatches.isInArena(inviter) != OlympiadMatches.isInArena(invited))
                        || (OlympiadMatches.idOf(inviter) != OlympiadMatches.idOf(invited))
                        || (OlympiadMatches.sideOf(inviter) != OlympiadMatches.sideOf(invited)))) {
            return MessageShown.of(
                    MessageKey.A_USER_CURRENTLY_PARTICIPATING_IN_THE_OLYMPIAD_CANNOT_SEND_PARTY_AND_FRIEND_INVITATIONS);
        }
        // Everybody in the party of a duelist fights, and a duelist cannot be killed.
        if (Duels.isEngaged(inviter) || Duels.isEngaged(invited)) {
            return about(
                    MessageKey.C1_CANNOT_DUEL_BECAUSE_C1_IS_ALREADY_ENGAGED_IN_A_DUEL,
                    Duels.isEngaged(inviter) ? inviter : invited);
        }
        return null;
    }

    private static ViewEvent refusalOfTheParty(Player inviter) {
        final Party party = inviter.getParty();
        if (party == null) {
            return null;
        }
        if (!party.isLeader(inviter)) {
            return MessageShown.of(MessageKey.ONLY_THE_LEADER_CAN_GIVE_OUT_INVITATIONS);
        }
        if (party.isInDimensionalRift()) {
            return ServerTextShown.of(ServerText.CANNOT_INVITE_IN_RIFT);
        }
        return party.getMemberCount() >= MOST_MEMBERS ? FULL : null;
    }

    private static MessageShown about(MessageKey key, Player player) {
        return MessageShown.of(key, new MessageParam.Text(player.getName()));
    }
}
