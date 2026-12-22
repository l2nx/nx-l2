/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.xml.SendMessageLocalisationData;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;

/** Who may be in one party. Asked for the invitation and again for the answer: much can happen between the two. */
public final class PartyRules {
    private static final int MOST_MEMBERS = 9;

    private PartyRules() {}

    /** @return {@code null} when the inviter may bring the player into their party, or begin one with them */
    public static ViewEvent refusal(Player inviter, Player invited) {
        if (invited == inviter) {
            return MessageShown.of(MessageKey.YOU_HAVE_INVITED_THE_WRONG_TARGET);
        }
        if (invited.isInOfflineMode() || inviter.isInOfflineMode()) {
            return text(inviter, "Player is in offline mode.");
        }
        if (inviter.isPartyBanned()) {
            return MessageShown.of(
                    MessageKey
                            .YOU_HAVE_BEEN_REPORTED_AS_AN_ILLEGAL_PROGRAM_USER_SO_PARTICIPATING_IN_A_PARTY_IS_NOT_ALLOWED);
        }
        if (invited.isPartyBanned()) {
            return refusalOfTheBanned(invited);
        }
        if (!invited.isVisibleFor(inviter)) {
            return MessageShown.of(MessageKey.THAT_IS_AN_INCORRECT_TARGET);
        }
        if (invited.isInParty()) {
            return about(MessageKey.C1_IS_A_MEMBER_OF_ANOTHER_PARTY_AND_CANNOT_BE_INVITED, invited);
        }
        if (invited.isCursedWeaponEquipped() || inviter.isCursedWeaponEquipped()) {
            return MessageShown.of(MessageKey.INVALID_TARGET);
        }
        if (invited.isJailed() || inviter.isJailed()) {
            return text(inviter, "You cannot invite a player while is in Jail.");
        }
        final ViewEvent inAGame = refusalInAGame(inviter, invited);
        return inAGame == null ? refusalOfTheParty(inviter) : inAGame;
    }

    /** For the other one of the two. */
    public static ViewEvent refusalOfTheBanned(Player banned) {
        return about(MessageKey.C1_HAS_BEEN_REPORTED_AS_AN_ILLEGAL_PROGRAM_USER_AND_CANNOT_JOIN_A_PARTY, banned);
    }

    private static ViewEvent refusalInAGame(Player inviter, Player invited) {
        if (inviter.isRegisteredOnEvent() || invited.isRegisteredOnEvent()) {
            if (!GeneralConfig.ALLOW_PARTY_IN_SAME_EVENT
                    || (inviter.getInstanceId() != invited.getInstanceId())
                    || !inviter.isRegisteredOnEvent()
                    || !invited.isRegisteredOnEvent()) {
                return text(inviter, "Event paticipants cannot be invited to parties.");
            }
            if (inviter.getTeam() != invited.getTeam()) {
                return text(inviter, "You cannot be invited to a party of another team.");
            }
        }
        if ((inviter.isInOlympiadMode() || invited.isInOlympiadMode())
                && ((inviter.isInOlympiadMode() != invited.isInOlympiadMode())
                        || (inviter.getOlympiadGameId() != invited.getOlympiadGameId())
                        || (inviter.getOlympiadSide() != invited.getOlympiadSide()))) {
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
            return text(inviter, "You cannot invite a player when you are in the Dimensional Rift.");
        }
        return party.getMemberCount() >= MOST_MEMBERS ? MessageShown.of(MessageKey.THE_PARTY_IS_FULL) : null;
    }

    private static MessageShown about(MessageKey key, Player player) {
        return MessageShown.of(key, new MessageParam.Text(player.getName()));
    }

    private static MessageShown text(Player reader, String line) {
        return MessageShown.of(
                MessageKey.PLAIN_TEXT,
                new MessageParam.Text(SendMessageLocalisationData.getLocalisation(reader, line)));
    }
}
