/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.HiddenGameMasters;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.matching.RoomPlayers;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.view.ChannelInvited;
import app.l2nx.highfive.party.view.PartyInvited;
import app.l2nx.highfive.request.PlayerRequests;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class InvitationByNameTest {
    private final RoomPlayers players = new RoomPlayers();
    private final Player inviter = players.enter("Alice", 80);
    private final Player other = players.enter("Dave", 80);

    @BeforeEach
    void hideOnlyFromPlayers() {
        // As WorldObject answers.
        when(other.isVisibleFor(any()))
                .thenAnswer(call ->
                        !other.isInvisible() || call.<Player>getArgument(0).isGM());
    }

    @AfterEach
    void close() {
        players.close();
    }

    @Nested
    class ToAParty {
        @Test
        void handle_shouldAnswerAsForNobody_whenTheGameMasterHides() {
            hideAsGameMaster();

            invite("Nobody");
            invite("Dave");

            verifyAnsweredAlike(MessageKey.YOU_MUST_FIRST_SELECT_A_USER_TO_INVITE_TO_YOUR_PARTY);
        }

        @Test
        void handle_shouldAskTheHiddenGameMaster_whenAnotherGameMasterInvites() {
            hideAsGameMaster();
            when(inviter.isGM()).thenReturn(true);

            invite("Dave");

            assertThat(players.told(other)).containsExactly(new PartyInvited("Alice", PartyDistributionType.RANDOM));
        }

        @Test
        void handle_shouldRefuseTheTarget_whenThePlayerIsInvisibleAndNoGameMaster() {
            when(other.isInvisible()).thenReturn(true);

            invite("Dave");

            assertThat(players.told(inviter)).containsExactly(MessageShown.of(MessageKey.THAT_IS_AN_INCORRECT_TARGET));
        }

        private void invite(String name) {
            WorldLoopExtension.runInPass(() ->
                    new InviteToPartyHandler().handle(inviter, new InviteToParty(name, PartyDistributionType.RANDOM)));
        }
    }

    @Nested
    class ToACommandChannel {
        @BeforeEach
        void leadAPartyWithTheRightToFormAChannel() {
            final Clan clan = mock(Clan.class);
            when(clan.getLevel()).thenReturn(5);
            when(inviter.getClan()).thenReturn(clan);
            when(inviter.isClanLeader()).thenReturn(true);
            RoomPlayers.party(inviter, players.enter("Bob", 80));
        }

        @ParameterizedTest(name = "in a party: {0}")
        @ValueSource(booleans = {false, true})
        void handle_shouldAnswerAsForNobody_whenTheGameMasterHides(boolean inAParty) {
            hideAsGameMaster();
            if (inAParty) {
                leadAParty();
            }

            invite("Nobody");
            invite("Dave");

            verifyAnsweredAlike(MessageKey.YOUR_TARGET_CANNOT_BE_FOUND);
        }

        @Test
        void handle_shouldAskTheHiddenGameMaster_whenAnotherGameMasterInvites() {
            hideAsGameMaster();
            leadAParty();
            when(inviter.isGM()).thenReturn(true);

            invite("Dave");

            assertThat(players.told(other)).endsWith(new ChannelInvited("Alice"));
        }

        @Test
        void handle_shouldAskThePlayer_whoIsInvisibleAndNoGameMaster() {
            when(other.isInvisible()).thenReturn(true);
            leadAParty();

            invite("Dave");

            assertThat(players.told(other)).endsWith(new ChannelInvited("Alice"));
        }

        private void leadAParty() {
            final Party party = RoomPlayers.party(other, players.enter("Erin", 80));
            when(party.getLeader()).thenReturn(other);
        }

        private void invite(String name) {
            WorldLoopExtension.runInPass(
                    () -> new InviteToCommandChannelHandler().handle(inviter, new InviteToCommandChannel(name)));
        }
    }

    private void hideAsGameMaster() {
        when(other.isGM()).thenReturn(true);
        when(other.isInvisible()).thenReturn(true);
        WorldLoopExtension.runInPass(() -> HiddenGameMasters.refresh(other));
    }

    private void verifyAnsweredAlike(MessageKey answer) {
        assertThat(players.told(inviter)).containsExactly(MessageShown.of(answer), MessageShown.of(answer));
        assertThat(players.told(other)).isEmpty();
        assertThat(WorldLoopExtension.callInPass(() -> PlayerRequests.isOpen(inviter) || PlayerRequests.isOpen(other)))
                .isFalse();
    }
}
