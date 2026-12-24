/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.party;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clan.SocialClasses;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;

/** Who may bring a party into a command channel. */
public final class CommandChannelRules {
    private static final int CLAN_LEVEL = 5;
    private static final int BARON = 5;
    private static final int STRATEGY_GUIDE = 8871;
    private static final int CLAN_IMPERIUM = 391;

    private CommandChannelRules() {}

    /**
     * A channel that is there takes in further parties by the word of its leader; only to form one needs a right.
     *
     * @return why not, {@code null} when the party of the other may come in
     */
    public static ViewEvent refusal(Player inviter, Player other) {
        final Party inviting = inviter.getParty();
        final Party joining = other.getParty();
        if ((inviting == null) || !inviting.isLeader(inviter) || !leadsItsChannel(inviter, inviting)) {
            return MessageShown.of(MessageKey.YOU_DO_NOT_HAVE_AUTHORITY_TO_INVITE_SOMEONE_TO_THE_COMMAND_CHANNEL);
        }
        if (joining == null) {
            return ServerTextShown.builder(ServerText.NO_PARTY_FOR_COMMAND_CHANNEL)
                    .text(other.getName())
                    .build();
        }
        if (joining == inviting) {
            return MessageShown.of(MessageKey.THAT_IS_AN_INCORRECT_TARGET);
        }
        if (joining.isInCommandChannel()) {
            return MessageShown.builder(MessageKey.C1_S_PARTY_IS_ALREADY_A_MEMBER_OF_THE_COMMAND_CHANNEL)
                    .text(other.getName())
                    .build();
        }
        return inviting.isInCommandChannel() || hasTheRight(inviter) || holdsTheGuide(inviter)
                ? null
                : MessageShown.of(
                        MessageKey
                                .COMMAND_CHANNELS_CAN_ONLY_BE_FORMED_BY_A_PARTY_LEADER_WHO_IS_ALSO_THE_LEADER_OF_A_LEVEL_5_CLAN);
    }

    /** The caller has asked for the {@link #refusal}. A leader without another right pays with the guide. */
    public static void join(Player inviter, Party joining) {
        final Party inviting = inviter.getParty();
        if (!inviting.isInCommandChannel()) {
            if (!hasTheRight(inviter)
                    && !ItemTransfers.take(ItemProcessType.FEE, inviter, STRATEGY_GUIDE, 1, inviter)) {
                return;
            }
            new CommandChannel(inviter);
        }
        inviting.getCommandChannel().addParty(joining);
    }

    private static boolean leadsItsChannel(Player inviter, Party inviting) {
        return !inviting.isInCommandChannel() || inviting.getCommandChannel().isLeader(inviter);
    }

    private static boolean hasTheRight(Player leader) {
        return (leader.isClanLeader() && (leader.getClan().getLevel() >= CLAN_LEVEL))
                || ((SocialClasses.of(leader) >= BARON) && (leader.getKnownSkill(CLAN_IMPERIUM) != null));
    }

    private static boolean holdsTheGuide(Player leader) {
        return leader.getInventory().getItemByItemId(STRATEGY_GUIDE) != null;
    }
}
