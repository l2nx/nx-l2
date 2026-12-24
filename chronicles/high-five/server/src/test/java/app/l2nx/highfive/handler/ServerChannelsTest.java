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
package app.l2nx.highfive.handler;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.chat.ChatChannel;
import app.l2nx.highfive.chat.ChatChannels;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.matching.ChannelRooms;
import app.l2nx.highfive.matching.MatchingRooms;
import app.l2nx.highfive.matching.PartySeekers;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;

/** A channel whose bean is forgotten would only show as a line that vanishes. */
class ServerChannelsTest {
    @ComponentScan(
            basePackageClasses = {ChatChannels.class, GroupChannels.class},
            useDefaultFilters = false,
            includeFilters =
                    @ComponentScan.Filter(
                            type = FilterType.REGEX,
                            pattern = ".*\\.(OpenChannels|GroupChannels|ChatChannels|ChatService|Snooping)"))
    static class Channels {}

    private static AnnotationConfigApplicationContext context() {
        final AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.register(Channels.class);
        context.registerBean(MatchingRooms.class, () -> new MatchingRooms(new PartySeekers()));
        context.registerBean(ChannelRooms.class);
        context.refresh();
        return context;
    }

    @Test
    void theServer_shouldHaveEveryChannelThePlayersOfHighFiveSpeakOn() {
        try (AnnotationConfigApplicationContext context = context()) {
            assertThat(context.getBean(ChatChannels.class)).isNotNull();
            assertThat(context.getBeansOfType(ChatChannel.class).values())
                    .extracting(ChatChannel::type)
                    .containsExactlyInAnyOrder(
                            ChatType.GENERAL,
                            ChatType.SHOUT,
                            ChatType.TRADE,
                            ChatType.HERO_VOICE,
                            ChatType.PARTY,
                            ChatType.PARTYROOM_ALL,
                            ChatType.PARTYROOM_COMMANDER,
                            ChatType.PARTYMATCH_ROOM,
                            ChatType.MPCC_ROOM,
                            ChatType.CLAN,
                            ChatType.ALLIANCE,
                            ChatType.BATTLEFIELD,
                            ChatType.PETITION_PLAYER,
                            ChatType.PETITION_GM);
        }
    }
}
