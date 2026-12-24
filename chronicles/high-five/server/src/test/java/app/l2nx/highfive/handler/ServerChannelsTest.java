/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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
