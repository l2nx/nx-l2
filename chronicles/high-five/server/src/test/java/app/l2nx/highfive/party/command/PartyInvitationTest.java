/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.PartyAnswer;
import app.l2nx.highfive.party.PartyTestObjects;
import app.l2nx.highfive.party.view.PartyInvitationAnswered;
import app.l2nx.highfive.party.view.PartyInvited;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.RequestingPlayers;
import java.util.List;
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
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PartyInvitationTest {
    private final RequestingPlayers players = new RequestingPlayers();
    private final Player leader = player("Leader");
    private final Player second = player("Second");
    private final Player bob = player("Bob");
    private MockedStatic<CharInfoTable> names;

    private Player player(String name) {
        final Player player = PartyTestObjects.shownInAParty(players.enter(name));
        when(player.getPort()).thenReturn(ClientPort.DETACHED);
        when(player.isVisibleFor(any())).thenReturn(true);
        doAnswer(call -> {
                    final Party party = call.getArgument(0);
                    when(player.getParty()).thenReturn(party);
                    when(player.isInParty()).thenReturn(party != null);
                    return null;
                })
                .when(player)
                .setParty(any());
        doAnswer(call -> {
                    final Party party = call.getArgument(0);
                    player.setParty(party);
                    party.addPartyMember(player);
                    return null;
                })
                .when(player)
                .joinParty(any());
        return player;
    }

    @BeforeEach
    void nameTheInvitedOne() {
        final CharInfoTable table = mock(CharInfoTable.class);
        final int handle = bob.getObjectId();
        when(table.getIdByName("Bob")).thenReturn(handle);
        names = mockStatic(CharInfoTable.class);
        names.when(CharInfoTable::getInstance).thenReturn(table);
    }

    @AfterEach
    void leaveTheWorld() {
        names.close();
        players.close();
    }

    private Party partyOf(Player first, Player... others) {
        return WorldLoopExtension.callInPass(() -> {
            final Party party = new Party(first, PartyDistributionType.BY_TURN);
            first.setParty(party);
            for (Player other : others) {
                other.joinParty(party);
            }
            return party;
        });
    }

    private void invites(Player inviter) {
        WorldLoopExtension.runInPass(() ->
                new InviteToPartyHandler().handle(inviter, new InviteToParty("Bob", PartyDistributionType.RANDOM)));
    }

    private void answers(PartyAnswer answer) {
        WorldLoopExtension.runInPass(
                () -> new AnswerPartyInvitationHandler().handle(bob, new AnswerPartyInvitation(answer)));
    }

    private boolean isBusy() {
        return WorldLoopExtension.callInPass(() -> PlayerRequests.isOpen(leader) || PlayerRequests.isOpen(bob));
    }

    @Nested
    class Accepted {
        @Test
        void party_shouldBegin_asTheInvitationSaid() {
            invites(leader);
            verify(bob).tell(new PartyInvited("Leader", PartyDistributionType.RANDOM));
            answers(PartyAnswer.ACCEPTED);

            verify(leader).tell(new PartyInvitationAnswered(PartyAnswer.ACCEPTED, PartyDistributionType.RANDOM));
            assertThat(bob.getParty()).isNotNull().isSameAs(leader.getParty());
            assertThat(WorldLoopExtension.callInPass(() -> bob.getParty().getDistributionType()))
                    .isEqualTo(PartyDistributionType.RANDOM);
            assertThat(isBusy()).isFalse();
        }

        @Test
        void party_shouldTakeTheInvitedOne_withItsOwnDistribution() {
            final Party party = partyOf(leader, second);
            invites(leader);
            verify(bob).tell(new PartyInvited("Leader", PartyDistributionType.BY_TURN));
            answers(PartyAnswer.ACCEPTED);

            assertThat(WorldLoopExtension.callInPass(party::getMembers)).containsExactly(leader, second, bob);
        }

        @Test
        void newParty_shouldKeepThePromise_whenTheOldOneIsGoneBeforeTheAnswer() {
            partyOf(leader, second);
            invites(leader);
            WorldLoopExtension.runInPass(() -> leader.getParty().disbandParty());
            answers(PartyAnswer.ACCEPTED);

            assertThat(WorldLoopExtension.callInPass(() -> bob.getParty().getDistributionType()))
                    .isEqualTo(PartyDistributionType.BY_TURN);
        }
    }

    @Nested
    class Declined {
        @Test
        void invitation_shouldFreeBoth_andBeginNoParty() {
            invites(leader);
            answers(PartyAnswer.DECLINED);

            verify(leader).tell(new PartyInvitationAnswered(PartyAnswer.DECLINED, null));
            assertThat(bob.getParty()).isNull();
            assertThat(isBusy()).isFalse();

            invites(leader);
            assertThat(isBusy()).as("invited again at once").isFalse();
        }
    }

    /** What is wrong before the invitation is wrong before the answer too. */
    @Nested
    class Refused {
        static Stream<Named<Consumer<PartyInvitationTest>>> obstacles() {
            return Stream.of(
                    Named.of("in jail", test -> when(test.bob.isJailed()).thenReturn(true)),
                    Named.of(
                            "in the olympiad",
                            test -> WorldLoopExtension.runInPass(() -> OlympiadMatches.enterArena(test.bob, 1, 1, 0))),
                    Named.of(
                            "on an event", test -> WorldLoopExtension.runInPass(() -> EventPlayers.register(test.bob))),
                    Named.of(
                            "with a cursed weapon",
                            test -> WorldLoopExtension.runInPass(() -> CursedHolders.take(test.leader, 8_190))),
                    Named.of(
                            "away from the client",
                            test -> when(test.bob.isInOfflineMode()).thenReturn(true)),
                    Named.of(
                            "led by a store without its owner",
                            test -> when(test.leader.isInOfflineMode()).thenReturn(true)),
                    Named.of(
                            "waiting for a duel", test -> WorldLoopExtension.runInPass(() -> Duels.agree(test.leader))),
                    Named.of("in another party", test -> test.partyOf(test.second, test.bob)));
        }

        @ParameterizedTest
        @MethodSource("obstacles")
        void invitation_shouldNotReachThePlayer(Consumer<PartyInvitationTest> obstacle) {
            obstacle.accept(PartyInvitationTest.this);
            invites(leader);

            verify(bob, never()).tell(any(PartyInvited.class));
            assertThat(isBusy()).isFalse();
        }

        @ParameterizedTest
        @MethodSource("obstacles")
        void answer_shouldComeTooLate(Consumer<PartyInvitationTest> obstacle) {
            invites(leader);
            obstacle.accept(PartyInvitationTest.this);
            answers(PartyAnswer.ACCEPTED);

            verify(leader).tell(new PartyInvitationAnswered(PartyAnswer.DECLINED, null));
            assertThat(leader.getParty()).isNull();
            assertThat(isBusy()).isFalse();
        }

        @Test
        void answer_shouldComeTooLate_whenTheInviterLeadsNoMore() {
            final Party party = partyOf(leader, second);
            invites(leader);
            WorldLoopExtension.runInPass(() -> party.setLeader(second));
            answers(PartyAnswer.ACCEPTED);

            verify(leader).tell(MessageShown.of(MessageKey.ONLY_THE_LEADER_CAN_GIVE_OUT_INVITATIONS));
            verify(bob).tell(ServerText.INVITATION_NO_LONGER_VALID);
            assertThat(bob.getParty()).isNull();
        }

        @Test
        void answer_shouldComeTooLate_whenTheInviterIsInAnotherParty() {
            invites(leader);
            partyOf(leader, second);
            answers(PartyAnswer.ACCEPTED);

            assertThat(bob.getParty()).isNull();
        }

        // Two were invited to the last place, by a leader and by the next one.
        @Test
        void secondAnswer_shouldComeTooLate_whenTheLastPlaceIsTaken() {
            final Party party = partyOf(
                    leader, second, player("P3"), player("P4"), player("P5"), player("P6"), player("P7"), player("P8"));
            invites(leader);
            WorldLoopExtension.runInPass(() -> player("Faster").joinParty(party));
            answers(PartyAnswer.ACCEPTED);

            verify(bob).tell(MessageShown.of(MessageKey.THE_PARTY_IS_FULL));
            verify(leader).tell(MessageShown.of(MessageKey.THE_PARTY_IS_FULL));
            assertThat(WorldLoopExtension.callInPass(party::getMemberCount)).isEqualTo(9);
        }
    }

    @Nested
    class Rights {
        @Test
        void onlyTheLeader_shouldInvite_dismissAndNameTheNextLeader() {
            final Party party = partyOf(leader, second, bob);
            WorldLoopExtension.runInPass(() -> {
                new InviteToPartyHandler().handle(second, new InviteToParty("Bob", PartyDistributionType.RANDOM));
                new DismissPartyMemberHandler().handle(second, new DismissPartyMember("Bob"));
                new ChangePartyLeaderHandler().handle(second, new ChangePartyLeader("Second"));

                assertThat(party.getMembers()).containsExactly(leader, second, bob);

                new ChangePartyLeaderHandler().handle(leader, new ChangePartyLeader("Second"));
                new DismissPartyMemberHandler().handle(second, new DismissPartyMember("Bob"));

                assertThat(party.getMembers()).containsExactly(second, leader);
            });
            assertThat(List.of(second.getParty(), leader.getParty())).containsOnly(party);
        }
    }
}
