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
import app.l2nx.highfive.clan.view.AllianceShown;
import app.l2nx.highfive.clan.view.AllianceShown.AlliedClan;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class ShowAllianceHandler implements ContextCommandHandler<Player, ShowAlliance> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowAlliance command) {
        final Clan clan = player.getClan();
        final Clan leading = clan == null ? null : ClanTable.getInstance().getClan(clan.getAllyId());
        if (leading == null) {
            player.tell(MessageKey.YOU_ARE_NOT_CURRENTLY_ALLIED_WITH_ANY_CLANS);
            return;
        }
        final AllianceShown shown = new AllianceShown(
                leading.getAllyName(),
                leading.getName(),
                leading.getLeaderName(),
                ClanTable.getInstance().getClanAllies(leading.getId()).stream()
                        .map(ShowAllianceHandler::viewOf)
                        .toList());
        player.tell(shown);
        tellInTheChat(player, shown);
    }

    private static AlliedClan viewOf(Clan clan) {
        return AlliedClan.builder()
                .name(clan.getName())
                .level(clan.getLevel())
                .leaderName(clan.getLeaderName())
                .members(clan.getMembersCount())
                .online(clan.getOnlineMembersCount())
                .build();
    }

    private static void tellInTheChat(Player player, AllianceShown shown) {
        player.tell(MessageKey.ALLIANCE_INFORMATION);
        player.tell(MessageShown.builder(MessageKey.ALLIANCE_NAME_S1)
                .text(shown.name())
                .build());
        player.tell(MessageShown.builder(MessageKey.ALLIANCE_LEADER_S2_OF_S1)
                .text(shown.leadingClanName())
                .text(shown.leaderName())
                .build());
        tellConnected(player, shown.online(), shown.members());
        player.tell(MessageShown.builder(MessageKey.AFFILIATED_CLANS_TOTAL_S1_CLAN_S)
                .number(shown.clans().size())
                .build());
        MessageKey line = MessageKey.CLAN_INFORMATION;
        for (AlliedClan clan : shown.clans()) {
            player.tell(line);
            player.tell(MessageShown.builder(MessageKey.CLAN_NAME_S1)
                    .text(clan.name())
                    .build());
            player.tell(MessageShown.builder(MessageKey.CLAN_LEADER_S1)
                    .text(clan.leaderName())
                    .build());
            player.tell(MessageShown.builder(MessageKey.CLAN_LEVEL_S1)
                    .number(clan.level())
                    .build());
            tellConnected(player, clan.online(), clan.members());
            line = MessageKey.EMPTY_4;
        }
        player.tell(MessageKey.EMPTY_5);
    }

    private static void tellConnected(Player player, int online, int members) {
        player.tell(MessageShown.builder(MessageKey.CONNECTION_S1_TOTAL_S2)
                .number(online)
                .number(members)
                .build());
    }
}
