/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.exchange;

import app.l2nx.highfive.data.xml.SendMessageLocalisationData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;

/** The answer to a player whose request for an exchange, or whose acceptance of one, is refused. */
public final class ExchangeRefusals {
    private ExchangeRefusals() {}

    /** @return {@code null} when the two may exchange */
    public static MessageShown of(Player player, Player partner) {
        if (player == partner) {
            return MessageShown.of(MessageKey.THAT_IS_AN_INCORRECT_TARGET);
        }
        if (!ExchangeRules.areTogether(player, partner)) {
            return MessageShown.of(MessageKey.YOUR_TARGET_IS_OUT_OF_RANGE);
        }
        final Obstacle own = ExchangeRules.obstacleOf(player);
        if (own != null) {
            return ofOwn(player, own);
        }
        final Obstacle partners = ExchangeRules.obstacleOf(partner);
        if (partners != null) {
            return ofPartner(player, partner, partners);
        }
        if (Exchanges.isOpen(player)) {
            return MessageShown.of(MessageKey.YOU_ARE_ALREADY_TRADING_WITH_SOMEONE);
        }
        return Exchanges.isOpen(partner)
                ? about(MessageKey.C1_IS_ALREADY_TRADING_WITH_ANOTHER_PERSON_PLEASE_TRY_AGAIN_LATER, partner)
                : null;
    }

    /** A message with the name of the other player in it. */
    public static MessageShown about(MessageKey message, Player other) {
        return MessageShown.of(
                message, new MessageParam.PlayerName(other.getAppearance().getVisibleName()));
    }

    private static MessageShown ofOwn(Player player, Obstacle obstacle) {
        return switch (obstacle) {
            case NOT_AUTHORIZED -> MessageShown.of(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            case REPORTED -> MessageShown.of(MessageKey.REPORTED_AS_ILLEGAL_PROGRAM);
            case OFFLINE, DEAD, TELEPORTING -> MessageShown.of(MessageKey.NOTHING_HAPPENED);
            case IN_OLYMPIAD -> olympiad(player);
            case CHAOTIC -> text(player, "You cannot trade while you are in a chaotic state.");
            case JAILED -> jail(player);
            case STORE_OPEN ->
                MessageShown.of(
                        MessageKey
                                .WHILE_OPERATING_A_PRIVATE_STORE_OR_WORKSHOP_YOU_CANNOT_DISCARD_DESTROY_OR_TRADE_AN_ITEM);
        };
    }

    private static MessageShown ofPartner(Player player, Player partner, Obstacle obstacle) {
        return switch (obstacle) {
            case NOT_AUTHORIZED, DEAD, TELEPORTING -> MessageShown.of(MessageKey.INVALID_TARGET);
            case REPORTED ->
                about(
                        MessageKey.C1_HAS_BEEN_REPORTED_AS_AN_ILLEGAL_PROGRAM_USER_AND_IS_CURRENTLY_BEING_INVESTIGATED,
                        partner);
            case OFFLINE -> MessageShown.of(MessageKey.PLAYER_NOT_ONLINE);
            case IN_OLYMPIAD -> olympiad(player);
            case CHAOTIC -> text(player, "You cannot request a trade while your target is in a chaotic state.");
            case JAILED -> jail(player);
            case STORE_OPEN ->
                MessageShown.of(
                        MessageKey
                                .WHILE_OPERATING_A_PRIVATE_STORE_OR_WORKSHOP_YOU_CANNOT_DISCARD_DESTROY_OR_TRADE_AN_ITEM);
        };
    }

    private static MessageShown olympiad(Player player) {
        return text(player, "A user currently participating in the Olympiad cannot accept or request a trade.");
    }

    private static MessageShown jail(Player player) {
        return text(player, "You cannot trade while you are in Jail.");
    }

    public static MessageShown text(Player player, String line) {
        return MessageShown.of(
                MessageKey.PLAIN_TEXT,
                new MessageParam.Text(SendMessageLocalisationData.getLocalisation(player, line)));
    }
}
