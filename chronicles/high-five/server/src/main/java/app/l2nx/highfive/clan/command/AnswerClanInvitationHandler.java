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
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.clan.ClanInvitation;
import app.l2nx.highfive.clan.ClanMembershipChanged;
import app.l2nx.highfive.clan.ClanMemberships;
import app.l2nx.highfive.clan.ClanRules;
import app.l2nx.highfive.clan.ClanWindows;
import app.l2nx.highfive.clan.view.ClanJoined;
import app.l2nx.highfive.clan.view.ClanMemberJoined;
import app.l2nx.highfive.clan.view.ClanMemberView;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.ReceivedRequest;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.skill.SkillList;
import org.springframework.stereotype.Component;

@Component
class AnswerClanInvitationHandler implements ContextCommandHandler<Player, AnswerClanInvitation> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, AnswerClanInvitation command) {
        final ReceivedRequest<ClanInvitation> received =
                PlayerRequests.take(player, ClanInvitation.class, command.accepted());
        if (received == null) {
            return;
        }
        final Player inviter = received.from();
        if (!command.accepted()) {
            player.tell(
                    MessageShown.builder(MessageKey.YOU_DIDN_T_RESPOND_TO_S1_S_INVITATION_JOINING_HAS_BEEN_CANCELLED)
                            .text(inviter.getName())
                            .build());
            inviter.tell(MessageShown.builder(MessageKey.S1_DID_NOT_RESPOND_INVITATION_TO_THE_CLAN_HAS_BEEN_CANCELLED)
                    .text(player.getName())
                    .build());
            return;
        }
        final int subunit = received.request().pledgeType();
        // The clan may have filled up or taken the right away since the question; the inviter is told why.
        if ((inviter.getClan() == null) || !ClanRules.mayInvite(inviter, player, subunit)) {
            player.tell(ServerText.INVITATION_NO_LONGER_VALID);
            return;
        }
        join(player, inviter.getClan(), subunit);
    }

    private static void join(Player player, Clan clan, int subunit) {
        player.tell(new ClanJoined(clan.getId()));
        if (subunit == Clan.SUBUNIT_ACADEMY) {
            player.setLvlJoinedAcademy(player.getLevel());
        }
        clan.addClanMember(player, subunit);
        player.setClanJoinExpiryTime(0);
        player.tell(MessageKey.ENTERED_THE_CLAN);
        clan.broadcastToOnlineMembers(MessageShown.builder(MessageKey.S1_HAS_JOINED_THE_CLAN)
                .text(player.getName())
                .build());
        giveResidentialSkills(player, clan);
        SkillList.showSoon(player);
        clan.broadcastToOtherOnlineMembers(
                new ClanMemberJoined(ClanMemberView.of(ClanMemberships.memberOf(player))), player);
        ClanWindows.tellChanged(clan);
        ClanWindows.show(player);
        player.broadcastUserInfo();
        SiegeSides.sideChanged(player);
        RelationUpdates.changedBothWays(player);
        DomainEvents.publish(new ClanMembershipChanged(player));
    }

    private static void giveResidentialSkills(Player player, Clan clan) {
        // They get them after the game.
        if (OlympiadMatches.isInArena(player)) {
            return;
        }
        final Castle castle =
                clan.getCastleId() > 0 ? CastleManager.getInstance().getCastleByOwner(clan) : null;
        if (castle != null) {
            castle.giveResidentialSkills(player);
        }
        final Fort fort = clan.getFortId() > 0 ? FortManager.getInstance().getFortByOwner(clan) : null;
        if (fort != null) {
            fort.giveResidentialSkills(player);
        }
    }
}
