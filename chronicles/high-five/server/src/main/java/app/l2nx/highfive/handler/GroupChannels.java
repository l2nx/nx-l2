/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.handler;

import app.l2nx.highfive.chat.ChatChannel;
import app.l2nx.highfive.chat.ChatRefusal;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.PetitionManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.matching.ChannelRooms;
import app.l2nx.highfive.matching.MatchingRooms;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The channels of groups. Each moves to the module of its group once that exists. */
@Configuration(proxyBeanMethods = false)
class GroupChannels {
    @Bean
    ChatChannel partyChannel() {
        return ChatChannel.builder()
                .type(ChatType.PARTY)
                .refusal(speaker -> speaker.isInParty() ? null : ChatRefusal.of(ServerText.NOT_IN_PARTY))
                .audience(speaker -> speaker.getParty().getMembers())
                .build();
    }

    @Bean
    ChatChannel commandChannelOfPartyLeaders() {
        return ChatChannel.builder()
                .type(ChatType.PARTYROOM_ALL)
                .refusal(silentUnless(speaker ->
                        isInCommandChannel(speaker) && speaker.getParty().isLeader(speaker)))
                .audience(speaker -> speaker.getParty().getCommandChannel().getMembers())
                .build();
    }

    @Bean
    ChatChannel commandChannelOfItsLeader() {
        return ChatChannel.builder()
                .type(ChatType.PARTYROOM_COMMANDER)
                .refusal(silentUnless(speaker -> isInCommandChannel(speaker)
                        && speaker.getParty().getCommandChannel().getLeader().equals(speaker)))
                .audience(speaker -> speaker.getParty().getCommandChannel().getMembers())
                .build();
    }

    @Bean
    ChatChannel matchRoomChannel(MatchingRooms rooms) {
        return ChatChannel.builder()
                .type(ChatType.PARTYMATCH_ROOM)
                .refusal(silentUnless(MatchingRooms::isInRoom))
                .audience(speaker -> rooms.roomOf(speaker).members())
                .build();
    }

    @Bean
    ChatChannel channelRoomChannel(ChannelRooms rooms) {
        return ChatChannel.builder()
                .type(ChatType.MPCC_ROOM)
                .refusal(silentUnless(speaker -> rooms.roomOf(speaker) != null))
                .audience(speaker -> rooms.roomOf(speaker).members())
                .build();
    }

    @Bean
    ChatChannel clanChannel() {
        return ChatChannel.builder()
                .type(ChatType.CLAN)
                .refusal(speaker -> speaker.getClan() == null ? ChatRefusal.of(ServerText.NOT_IN_CLAN) : null)
                .audience(speaker -> speaker.getClan().getOnlineMembers(0))
                .build();
    }

    @Bean
    ChatChannel allianceChannel() {
        return ChatChannel.builder()
                .type(ChatType.ALLIANCE)
                .refusal(speaker ->
                        (speaker.getClan() == null) || (speaker.getClan().getAllyId() == 0)
                                ? ChatRefusal.of(ServerText.NOT_IN_ALLIANCE)
                                : null)
                .audience(GroupChannels::alliesOf)
                .build();
    }

    @Bean
    ChatChannel battlefieldChannel() {
        return ChatChannel.builder()
                .type(ChatType.BATTLEFIELD)
                .refusal(silentUnless(
                        speaker -> TerritoryWarManager.getInstance().getRegisteredTerritoryId(speaker) > 0))
                .audience(GroupChannels::sideOf)
                .build();
    }

    @Bean
    ChatChannel petitionerChannel() {
        return consultation(ChatType.PETITION_PLAYER);
    }

    @Bean
    ChatChannel petitionAnswerChannel() {
        return consultation(ChatType.PETITION_GM);
    }

    private static ChatChannel consultation(ChatType type) {
        return ChatChannel.builder()
                .type(type)
                .refusal(speaker -> PetitionManager.getInstance().isPlayerInConsultation(speaker)
                        ? null
                        : ChatRefusal.of(MessageKey.NOT_IN_PETITION_CHAT))
                .audience(speaker -> PetitionManager.getInstance().consultationOf(speaker))
                .heardByWhoIgnores(true)
                .archive((speaker, message) -> PetitionManager.getInstance().archive(speaker, message))
                .build();
    }

    private static Function<Player, ChatRefusal> silentUnless(Predicate<Player> allowed) {
        return speaker -> allowed.test(speaker) ? null : ChatRefusal.SILENT;
    }

    private static boolean isInCommandChannel(Player speaker) {
        return speaker.isInParty() && speaker.getParty().isInCommandChannel();
    }

    private static Collection<Player> alliesOf(Player speaker) {
        final List<Player> audience = new ArrayList<>();
        for (Clan clan : ClanTable.getInstance().getClanAllies(speaker.getClan().getAllyId())) {
            audience.addAll(clan.getOnlineMembers(0));
        }
        return audience;
    }

    private static Collection<Player> sideOf(Player speaker) {
        final TerritoryWarManager wars = TerritoryWarManager.getInstance();
        final int territoryId = wars.getRegisteredTerritoryId(speaker);
        return World.getPlayers().stream()
                .filter(player -> wars.getRegisteredTerritoryId(player) == territoryId)
                .toList();
    }
}
