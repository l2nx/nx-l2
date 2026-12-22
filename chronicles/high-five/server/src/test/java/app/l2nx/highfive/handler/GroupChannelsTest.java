/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.handler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.ChatChannel;
import app.l2nx.highfive.chat.ChatRefusal;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.view.ChatMessage;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.managers.PetitionManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class GroupChannelsTest {
    private final GroupChannels channels = new GroupChannels();
    private final Player speaker = mock(Player.class);
    private final Player member = mock(Player.class);

    @Test
    void party_shouldReachItsMembers_andRefuseWhoHasNone() {
        assertThat(channels.partyChannel().refusal().apply(speaker)).isNotNull();

        joinParty();

        assertThat(channels.partyChannel().refusal().apply(speaker)).isNull();
        assertThat(channels.partyChannel().audience().apply(speaker)).containsExactly(speaker, member);
    }

    @Test
    void commandChannel_shouldBeForPartyLeaders_andTheOtherForItsLeaderOnly() {
        final Party party = joinParty();
        final CommandChannel commandChannel = mock(CommandChannel.class);
        when(party.isInCommandChannel()).thenReturn(true);
        when(party.getCommandChannel()).thenReturn(commandChannel);
        when(commandChannel.getLeader()).thenReturn(member);

        assertThat(channels.commandChannelOfPartyLeaders().refusal().apply(speaker))
                .isSameAs(ChatRefusal.SILENT);
        when(party.isLeader(speaker)).thenReturn(true);
        assertThat(channels.commandChannelOfPartyLeaders().refusal().apply(speaker))
                .isNull();
        assertThat(channels.commandChannelOfItsLeader().refusal().apply(speaker))
                .isSameAs(ChatRefusal.SILENT);
        when(commandChannel.getLeader()).thenReturn(speaker);
        assertThat(channels.commandChannelOfItsLeader().refusal().apply(speaker))
                .isNull();
    }

    @Test
    void clanAndAlliance_shouldRefuseWhoIsInNone() {
        assertThat(channels.clanChannel().refusal().apply(speaker)).isNotNull();
        assertThat(channels.allianceChannel().refusal().apply(speaker)).isNotNull();

        final Clan clan = mock(Clan.class);
        when(speaker.getClan()).thenReturn(clan);

        assertThat(channels.clanChannel().refusal().apply(speaker)).isNull();
        assertThat(channels.allianceChannel().refusal().apply(speaker)).isNotNull();
        when(clan.getAllyId()).thenReturn(7);
        assertThat(channels.allianceChannel().refusal().apply(speaker)).isNull();
    }

    @Test
    void petition_shouldBeForTheTwoOfAConsultation_whoeverIgnoresWhom_andKeepItsLines() {
        final PetitionManager petitions = mock(PetitionManager.class);
        final ChatMessage line = ChatMessage.ofServer(ChatType.PETITION_GM, "Helper", "hi");

        try (MockedStatic<PetitionManager> managers = mockStatic(PetitionManager.class)) {
            managers.when(PetitionManager::getInstance).thenReturn(petitions);
            for (ChatChannel channel : List.of(channels.petitionerChannel(), channels.petitionAnswerChannel())) {
                when(petitions.isPlayerInConsultation(speaker)).thenReturn(false);
                assertThat(channel.refusal().apply(speaker)).isNotNull();

                when(petitions.isPlayerInConsultation(speaker)).thenReturn(true);
                when(petitions.consultationOf(speaker)).thenReturn(List.of(speaker, member));
                assertThat(channel.refusal().apply(speaker)).isNull();
                assertThat(channel.audience().apply(speaker)).containsExactly(speaker, member);
                assertThat(channel.heardByWhoIgnores()).isTrue();
                channel.archive().accept(speaker, line);
            }
        }

        verify(petitions, times(2)).archive(speaker, line);
    }

    private Party joinParty() {
        final Party party = mock(Party.class);
        when(party.getMembers()).thenReturn(List.of(speaker, member));
        when(speaker.isInParty()).thenReturn(true);
        when(speaker.getParty()).thenReturn(party);
        return party;
    }
}
