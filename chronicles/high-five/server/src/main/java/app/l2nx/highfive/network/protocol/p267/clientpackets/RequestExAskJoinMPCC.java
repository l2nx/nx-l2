/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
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
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.clan.SocialClasses;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.RequestKind;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExAskJoinMPCC;

/**
 * Format: (ch) S<br>
 * D0 0D 00 5A 00 77 00 65 00 72 00 67 00 00 00
 * @author chris_00
 */
public class RequestExAskJoinMPCC extends ClientPacket {
    private String name;

    @Override
    protected void readImpl() {
        name = readString();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        final Player target = World.getPlayer(name);
        if (target == null) {
            return;
        }

        // invite yourself? ;)
        if (player.isInParty() && target.isInParty() && player.getParty().equals(target.getParty())) {
            return;
        }

        MessageShownBuilder sm;

        // activeChar is in a Party?
        if (player.isInParty()) {
            final Party activeParty = player.getParty();

            // activeChar is PartyLeader? && activeChars Party is already in a CommandChannel?
            if (activeParty.getLeader().equals(player)) {
                // If activeChars Party is in CC, is activeChar CCLeader?
                if (activeParty.isInCommandChannel()
                        && activeParty.getCommandChannel().getLeader().equals(player)) {
                    // in CC and the CCLeader
                    // target in a party?
                    if (target.isInParty()) {
                        // targets party already in a CChannel?
                        if (target.getParty().isInCommandChannel()) {
                            sm = MessageShown.builder(MessageKey.C1_S_PARTY_IS_ALREADY_A_MEMBER_OF_THE_COMMAND_CHANNEL);
                            sm.text(target.getName());
                            player.tell(sm.build());
                        } else {
                            // ready to open a new CC
                            // send request to targets Party's PartyLeader
                            askJoinMPCC(player, target);
                        }
                    } else {
                        player.tell(ServerTextShown.builder(ServerText.NO_PARTY_FOR_COMMAND_CHANNEL)
                                .text(target.getName())
                                .build());
                    }
                } else if (activeParty.isInCommandChannel()
                        && !activeParty.getCommandChannel().getLeader().equals(player)) {
                    // in CC, but not the CCLeader
                    sm = MessageShown.builder(
                            MessageKey.YOU_DO_NOT_HAVE_AUTHORITY_TO_INVITE_SOMEONE_TO_THE_COMMAND_CHANNEL);
                    player.tell(sm.build());
                } else {
                    // target in a party?
                    if (target.isInParty()) {
                        // targets party already in a CChannel?
                        if (target.getParty().isInCommandChannel()) {
                            sm = MessageShown.builder(MessageKey.C1_S_PARTY_IS_ALREADY_A_MEMBER_OF_THE_COMMAND_CHANNEL);
                            sm.text(target.getName());
                            player.tell(sm.build());
                        } else {
                            // ready to open a new CC
                            // send request to targets Party's PartyLeader
                            askJoinMPCC(player, target);
                        }
                    } else {
                        player.tell(ServerTextShown.builder(ServerText.NO_PARTY_FOR_COMMAND_CHANNEL)
                                .text(target.getName())
                                .build());
                    }
                }
            } else {
                player.tell(MessageKey.YOU_DO_NOT_HAVE_AUTHORITY_TO_INVITE_SOMEONE_TO_THE_COMMAND_CHANNEL);
            }
        }
    }

    private void askJoinMPCC(Player requestor, Player target) {
        boolean hasRight = false;
        if (requestor.isClanLeader() && (requestor.getClan().getLevel() >= 5)) {
            // Clan leader of level5 Clan or higher.
            hasRight = true;
        } else if (requestor.getInventory().getItemByItemId(8871) != null) {
            // 8871 Strategy Guide.
            // TODO: Should destroyed after successful invite?
            hasRight = true;
        } else if ((SocialClasses.of(requestor) >= 5) && (requestor.getKnownSkill(391) != null)) {
            // At least Baron or higher and the skill Clan Imperium.
            hasRight = true;
        }

        if (!hasRight) {
            requestor.tell(
                    MessageKey
                            .COMMAND_CHANNELS_CAN_ONLY_BE_FORMED_BY_A_PARTY_LEADER_WHO_IS_ALSO_THE_LEADER_OF_A_LEVEL_5_CLAN);
            return;
        }

        // Get the target's party leader, and do whole actions on him.
        final Player targetLeader = target.getParty().getLeader();
        MessageShownBuilder sm;
        if (!targetLeader.isProcessingRequest()) {
            requestor.onTransactionRequest(targetLeader, RequestKind.COMMAND_CHANNEL);
            sm = MessageShown.builder(MessageKey.C1_IS_INVITING_YOU_TO_A_COMMAND_CHANNEL_DO_YOU_ACCEPT);
            sm.text(requestor.getName());
            targetLeader.tell(sm.build());
            targetLeader.sendPacket(new ExAskJoinMPCC(requestor.getName()));
            requestor.tell(ServerTextShown.builder(ServerText.INVITED_TO_COMMAND_CHANNEL)
                    .text(targetLeader.getName())
                    .build());
        } else {
            sm = MessageShown.builder(MessageKey.C1_IS_ON_ANOTHER_TASK_PLEASE_TRY_AGAIN_LATER);
            sm.text(targetLeader.getName());
            requestor.tell(sm.build());
        }
    }
}
