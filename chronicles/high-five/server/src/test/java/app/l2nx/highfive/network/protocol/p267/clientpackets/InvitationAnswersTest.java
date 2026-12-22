/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clan.AllianceInvitation;
import app.l2nx.highfive.clan.ClanInvitation;
import app.l2nx.highfive.duel.DuelChallenge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.matching.PartyMatchRoom;
import app.l2nx.highfive.entity.groups.matching.PartyMatchRoomList;
import app.l2nx.highfive.friend.FriendInvitation;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.CommandChannelInvitation;
import app.l2nx.highfive.party.PartyMatchingRooms;
import app.l2nx.highfive.party.PartyRoomInvitation;
import app.l2nx.highfive.request.PlayerRequest;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.RequestingPlayers;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

/** Much can happen between an invitation and its answer: what allowed the first is asked again for the second. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class InvitationAnswersTest {
    private static final int ROOM = 268_440;

    private final RequestingPlayers players = new RequestingPlayers();
    private final Player inviter = players.enter("Alice");
    private final Player invited = players.enter("Bob");
    private final Party inviting = mock(Party.class);
    private final Party joining = mock(Party.class);
    private final CommandChannel channel = mock(CommandChannel.class);

    @AfterEach
    void leaveTheWorld() {
        players.close();
    }

    private void invite(PlayerRequest invitation) {
        WorldLoopExtension.runInPass(() -> PlayerRequests.ask(inviter, invited, invitation));
    }

    @Nested
    class IntoAChannel {
        @BeforeEach
        void twoLeadersAndAChannel() {
            when(inviter.getParty()).thenReturn(inviting);
            when(invited.getParty()).thenReturn(joining);
            when(inviting.isLeader(inviter)).thenReturn(true);
            when(joining.isLeader(invited)).thenReturn(true);
            when(inviting.isInCommandChannel()).thenReturn(true);
            when(inviting.getCommandChannel()).thenReturn(channel);
            when(channel.isLeader(inviter)).thenReturn(true);
            final Clan clan = mock(Clan.class);
            when(clan.getLevel()).thenReturn(5);
            when(inviter.isClanLeader()).thenReturn(true);
            when(inviter.getClan()).thenReturn(clan);
            when(inviter.getInventory()).thenReturn(mock());
        }

        private void accept() {
            Packets.send(invited, new RequestExAcceptJoinMPCC(), 1);
        }

        @Test
        void accept_shouldBringThePartyIntoTheChannel() {
            invite(new CommandChannelInvitation());

            accept();

            verify(channel).addParty(joining);
        }

        static Stream<Named<Consumer<InvitationAnswersTest>>> changes() {
            return Stream.of(
                    Named.of(
                            "the invited player leads no more",
                            it -> when(it.joining.isLeader(it.invited)).thenReturn(false)),
                    Named.of(
                            "the inviter leads no more",
                            it -> when(it.inviting.isLeader(it.inviter)).thenReturn(false)),
                    Named.of(
                            "another one leads the channel",
                            it -> when(it.channel.isLeader(it.inviter)).thenReturn(false)),
                    Named.of(
                            "the invited party is in a channel",
                            it -> when(it.joining.isInCommandChannel()).thenReturn(true)),
                    Named.of(
                            "the inviter has lost the right",
                            it -> when(it.inviter.isClanLeader()).thenReturn(false)),
                    Named.of(
                            "the invited player has no party",
                            it -> when(it.invited.getParty()).thenReturn(null)));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void accept_shouldBringNobody_whenTheInvitationNoLongerHolds(Consumer<InvitationAnswersTest> change) {
            invite(new CommandChannelInvitation());
            change.accept(InvitationAnswersTest.this);

            accept();

            verify(channel, never()).addParty(any());
            verify(invited).tell(ServerText.INVITATION_NO_LONGER_VALID);
        }
    }

    @Test
    void accept_shouldEnterNoRoom_whenTheInviterIsNotItsOwnerAnyMore() {
        final PartyMatchRoom room = mock(PartyMatchRoom.class);
        WorldLoopExtension.runInPass(() -> {
            PartyMatchRoomList.getInstance().addPartyMatchRoom(ROOM, room);
            PartyMatchingRooms.enter(inviter, ROOM);
        });
        when(room.getOwner()).thenReturn(mock(Player.class));
        invite(new PartyRoomInvitation());

        Packets.send(invited, new AnswerJoinPartyRoom(), 1);

        verify(room, never()).addMember(any());
        verify(invited).tell(ServerText.INVITATION_NO_LONGER_VALID);
        WorldLoopExtension.runInPass(() -> PartyMatchRoomList.getInstance().deleteRoom(ROOM));
    }

    @ParameterizedTest(name = "into an alliance: {0}, the inviter still has a clan: {1}")
    @CsvSource({"false, false", "true, false", "false, true", "true, true"})
    void accept_shouldJoinNothing_whenTheClanMayNotInviteAnyMore(boolean alliance, boolean inAClan) {
        // It refuses whatever it is asked.
        when(inviter.getClan()).thenReturn(inAClan ? mock(Clan.class) : null);
        invite(alliance ? new AllianceInvitation() : new ClanInvitation(0));

        Packets.send(invited, alliance ? new RequestAnswerJoinAlly() : new RequestAnswerJoinPledge(), 1);

        verify(invited).tell(ServerText.INVITATION_NO_LONGER_VALID);
    }

    private boolean mayAskAgain(PlayerRequest request) {
        return WorldLoopExtension.callInPass(() -> PlayerRequests.ask(inviter, invited, request));
    }

    @ParameterizedTest(name = "{1} answered with {2}")
    @MethodSource
    void refusal_shouldKeepTheInviterFromAskingAgainAtOnce(PlayerRequest request, ClientPacket answer, Object[] body) {
        when(invited.getAppearance()).thenReturn(mock(PlayerAppearance.class));
        invite(request);

        Packets.send(invited, answer, body);

        assertThat(mayAskAgain(request)).isFalse();
        verify(inviter)
                .tell(ServerTextShown.builder(ServerText.DECLINED_JUST_NOW)
                        .text("Bob")
                        .build());
    }

    static Stream<Arguments> refusal_shouldKeepTheInviterFromAskingAgainAtOnce() {
        return Stream.of(
                answered(new ClanInvitation(0), new RequestAnswerJoinPledge(), 0),
                answered(new AllianceInvitation(), new RequestAnswerJoinAlly(), 0),
                answered(new PartyRoomInvitation(), new AnswerJoinPartyRoom(), 0),
                answered(new PartyRoomInvitation(), new AnswerJoinPartyRoom(), 2),
                answered(new CommandChannelInvitation(), new RequestExAcceptJoinMPCC(), 0),
                answered(new FriendInvitation(), new RequestAnswerFriendInvite(), 0),
                answered(new DuelChallenge(false), new RequestDuelAnswerStart(), 0, 0, 0),
                answered(new DuelChallenge(true), new RequestDuelAnswerStart(), 0, 0, -1));
    }

    // Each is refused for another reason than the answer.
    @ParameterizedTest(name = "{1}")
    @MethodSource
    void acceptance_shouldLetTheInviterAskAgain(PlayerRequest request, ClientPacket answer, Object[] body) {
        invite(request);

        Packets.send(invited, answer, body);

        assertThat(mayAskAgain(request)).isTrue();
    }

    static Stream<Arguments> acceptance_shouldLetTheInviterAskAgain() {
        return Stream.of(
                answered(new ClanInvitation(0), new RequestAnswerJoinPledge(), 1),
                answered(new AllianceInvitation(), new RequestAnswerJoinAlly(), 1),
                answered(new PartyRoomInvitation(), new AnswerJoinPartyRoom(), 1),
                answered(new CommandChannelInvitation(), new RequestExAcceptJoinMPCC(), 1));
    }

    private static Arguments answered(PlayerRequest request, ClientPacket answer, Object... body) {
        return Arguments.of(request, Named.of(answer.getClass().getSimpleName(), answer), body);
    }
}
