/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.groups;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.event.DomainEvent;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.mechanics.sevensigns.SevenSignsFestival;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.PartyChanged;
import app.l2nx.highfive.party.PartySettings;
import app.l2nx.highfive.party.PartyTestObjects;
import app.l2nx.highfive.party.PartyXpSettings;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatcher;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock("GameSettings.CLASS_BALANCE")
@ResourceLock("GameSettings.RATES")
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.PARTY_XP")
@ResourceLock("GameSettings.PARTY")
class PartyTest {
    private final Player leader = player(268_200_001, "Leader");
    private final Player second = player(268_200_002, "Second");
    private final Player third = player(268_200_003, "Third");

    private static Player player(int objectId, String name) {
        final Player player = mock(Player.class);
        when(player.getPort()).thenReturn(ClientPort.DETACHED);
        when(player.getObjectId()).thenReturn(objectId);
        when(player.getName()).thenReturn(name);
        return PartyTestObjects.shownInAParty(player);
    }

    private Party partyOfThree() {
        return WorldLoopExtension.callInPass(() -> {
            final Party party = new Party(leader, PartyDistributionType.FINDERS_KEEPERS);
            party.addPartyMember(second);
            party.addPartyMember(third);
            return party;
        });
    }

    @Nested
    class MembersNear {
        private static final int RANGE = 500;

        @BeforeEach
        void standTogether() {
            for (Player member : List.of(leader, second, third)) {
                when(member.isInsideRadius3D(leader, RANGE)).thenReturn(true);
            }
        }

        private List<Player> nearTheLeader() {
            final Party party = partyOfThree();
            return WorldLoopExtension.callInPass(() -> party.membersNear(leader, RANGE));
        }

        @Test
        void membersNear_shouldBeThePlayerAndAllAround() {
            assertThat(nearTheLeader()).containsExactly(leader, second, third);
        }

        @Test
        void membersNear_shouldLeaveOutTheFarTheDeadAndThoseOfAnotherInstance() {
            when(second.isInsideRadius3D(leader, RANGE)).thenReturn(false);
            when(third.isDead()).thenReturn(true);
            assertThat(nearTheLeader()).containsExactly(leader);

            when(third.isDead()).thenReturn(false);
            when(third.getInstanceId()).thenReturn(1);
            assertThat(nearTheLeader()).containsExactly(leader);
        }

        /** The leader comes first and is gone when the others would be measured. */
        @Test
        void membersNear_shouldHaveMeasuredAll_beforeTheFirstIsMoved() {
            final List<Player> near = nearTheLeader();
            when(second.isInsideRadius3D(leader, RANGE)).thenReturn(false);
            when(third.isInsideRadius3D(leader, RANGE)).thenReturn(false);

            assertThat(near).containsExactly(leader, second, third);
        }
    }

    @Nested
    class DistributeXpAndSp {
        private final ChangedSetting<PartyXpSettings> shares =
                ChangedSetting.of(GameSettings.PARTY_XP, "gaps=0-9 100%, 10-99 0%");
        private final ChangedSetting<RatesSettings> rateSettings = ChangedSetting.of(GameSettings.RATES, new String[0]);
        private BusyMassWork crowd;

        @BeforeEach
        void letACrowdTakeTheTime() {
            crowd = new BusyMassWork();
        }

        @AfterEach
        void restore() {
            shares.close();
            rateSettings.close();
            crowd.close();
        }

        @Test
        void distributeXpAndSp_shouldPayTheShareOfTheDeath_whenAMemberLeavesOrChangesItsLevelMeanwhile() {
            final Party party = partyOfThree();
            final List<Player> members = List.of(leader, second, third);
            for (Player member : members) {
                when(member.getLevel()).thenReturn(80);
                when(member.controller()).thenReturn(member);
                when(member.getPlayerClass()).thenReturn(PlayerClass.FIGHTER);
                when(member.calcStat(any(), anyDouble(), any(), any())).thenAnswer(call -> call.getArgument(1));
            }

            WorldLoopExtension.runInPass(() ->
                    party.distributeXpAndSp(30_000, 3_000, members, 80, 1_000, mock(Attackable.class), 1_000, false));
            verify(third, never()).addExpAndSp(anyDouble(), anyDouble(), anyBoolean());
            when(second.getLevel()).thenReturn(20);
            WorldLoopExtension.runInPass(() -> party.removePartyMember(third, PartyMessageType.LEFT));
            crowd.end();

            final double share = paid(leader);
            assertThat(share).isPositive();
            assertThat(paid(second)).isEqualTo(share);
            assertThat(paid(third)).isEqualTo(share);
        }

        private static double paid(Player member) {
            final ArgumentCaptor<Double> exp = ArgumentCaptor.forClass(Double.class);
            verify(member).addExpAndSp(exp.capture(), anyDouble(), anyBoolean());
            return exp.getValue();
        }
    }

    @Nested
    class GetMembers {
        @Test
        void getMembers_shouldBeAReadOnlySnapshotInJoiningOrder() {
            final Party party =
                    WorldLoopExtension.callInPass(() -> new Party(leader, PartyDistributionType.FINDERS_KEEPERS));

            final List<Player> actual = WorldLoopExtension.callInPass(() -> {
                party.addPartyMember(third);
                party.addPartyMember(second);
                final List<Player> snapshot = party.getMembers();
                party.removePartyMember(third, PartyMessageType.LEFT);
                return snapshot;
            });

            assertThat(actual).containsExactly(leader, third, second);
            assertThatThrownBy(() -> actual.add(leader)).isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    class AddPartyMember {
        @Test
        void addPartyMember_shouldAddOnce_whenThePlayerIsAlreadyAMember() {
            final Party party = partyOfThree();

            final List<Player> actual = WorldLoopExtension.callInPass(() -> {
                party.addPartyMember(second);
                return party.getMembers();
            });

            assertThat(actual).containsExactly(leader, second, third);
        }
    }

    @Nested
    class Lookups {
        @Test
        void getMember_shouldAnswerByPartyWindowPosition() {
            final Party party = partyOfThree();

            final List<Player> actual = WorldLoopExtension.callInPass(
                    () -> List.of(party.getMember(0), party.getMember(1), party.getMember(2)));

            assertThat(actual).containsExactly(leader, second, third);
        }

        @Test
        void containsPlayer_shouldAnswerFromTheLiveList() {
            final Party party = partyOfThree();
            final Player stranger = player(268_200_009, "Stranger");

            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                final boolean before = party.containsPlayer(third);
                party.removePartyMember(third, PartyMessageType.LEFT);
                return List.of(before, party.containsPlayer(third), party.containsPlayer(stranger));
            });

            assertThat(actual).containsExactly(true, false, false);
        }

        @Test
        void isLeader_shouldAnswerForTheFirstMember() {
            final Party party = partyOfThree();

            final List<Boolean> actual =
                    WorldLoopExtension.callInPass(() -> List.of(party.isLeader(leader), party.isLeader(second)));

            assertThat(actual).containsExactly(true, false);
        }

        @Test
        void getRandomPlayer_shouldPickAMember() {
            final Party party = partyOfThree();

            final Player actual = WorldLoopExtension.callInPass(party::getRandomPlayer);

            assertThat(actual).isIn(leader, second, third);
        }

        @Test
        void getPlayerByName_shouldIgnoreCase() {
            final Party party = partyOfThree();

            final Player actual = WorldLoopExtension.callInPass(() -> party.getPlayerByName("third"));

            assertThat(actual).isSameAs(third);
        }
    }

    @Nested
    class CollectMembers {
        @Test
        void collectMembers_shouldAppendTheMembersInJoiningOrder() {
            final Party party = partyOfThree();

            final List<Player> actual = WorldLoopExtension.callInPass(() -> {
                final List<Player> target = new ArrayList<>(List.of(party.getMember(2)));
                party.collectMembers(target);
                return target;
            });

            assertThat(actual).containsExactly(third, leader, second, third);
        }
    }

    @Nested
    class SetLeader {
        @Test
        void setLeader_shouldSwapTheNewLeaderWithTheOldOne() {
            final Party party = partyOfThree();

            final List<Player> actual = WorldLoopExtension.callInPass(() -> {
                party.setLeader(third);
                return party.getMembers();
            });

            assertThat(actual).containsExactly(third, second, leader);
        }

        @Test
        void setLeader_shouldKeepTheOrder_whenThePlayerIsNotAMember() {
            final Party party = partyOfThree();
            final Player stranger = player(268_200_009, "Stranger");

            final List<Player> actual = WorldLoopExtension.callInPass(() -> {
                party.setLeader(stranger);
                return party.getMembers();
            });

            assertThat(actual).containsExactly(leader, second, third);
            verify(stranger).tell(MessageKey.YOU_MAY_ONLY_TRANSFER_PARTY_LEADERSHIP_TO_ANOTHER_MEMBER_OF_THE_PARTY);
        }
    }

    @Nested
    class RemovePartyMember {
        @Test
        void removePartyMember_shouldKeepTheOrderOfTheOthers() {
            final Party party = partyOfThree();

            final List<Player> actual = WorldLoopExtension.callInPass(() -> {
                party.removePartyMember(second, PartyMessageType.LEFT);
                return party.getMembers();
            });

            assertThat(actual).containsExactly(leader, third);
            verify(second).setParty(null);
        }

        @Test
        void removePartyMember_shouldDisbandTheParty_whenTwoMembersAreLeft() {
            final Party party = WorldLoopExtension.callInPass(() -> {
                final Party pair = new Party(leader, PartyDistributionType.FINDERS_KEEPERS);
                pair.addPartyMember(second);
                return pair;
            });

            final int actual = WorldLoopExtension.callInPass(() -> {
                party.removePartyMember(second, PartyMessageType.LEFT);
                return party.getMemberCount();
            });

            assertThat(actual).isZero();
            verify(leader).setParty(null);
            verify(second).setParty(null);
        }

        @Test
        void removePartyMember_shouldTellTheFestivalOfTheLastOne_whenOnlyThisOneIsSignedUp() {
            when(second.isFestivalParticipant()).thenReturn(true);
            final SevenSignsFestival festival = mock(SevenSignsFestival.class);

            try (MockedStatic<SevenSignsFestival> festivals = mockStatic(SevenSignsFestival.class)) {
                festivals.when(SevenSignsFestival::getInstance).thenReturn(festival);
                WorldLoopExtension.runInPass(() -> {
                    final Party party = new Party(leader, PartyDistributionType.FINDERS_KEEPERS);
                    party.addPartyMember(second);
                    party.removePartyMember(second, PartyMessageType.LEFT);
                });
            }

            verify(festival).updateParticipants(second, null);
        }
    }

    @Nested
    class DisbandInChannel {
        private final Player otherLeader = player(268_200_011, "OtherLeader");
        private final Player otherMember = player(268_200_012, "OtherMember");
        private final Player lastLeader = player(268_200_021, "LastLeader");
        private final Player lastMember = player(268_200_022, "LastMember");

        private static final ArgumentMatcher<DomainEvent> WITHOUT_A_PLAYER =
                event -> (event instanceof PartyChanged changed) && (changed.player() == null);

        private record Channel(CommandChannel channel, Party other, Party last) {}

        private Party pair(Player first, Player next) {
            final Party pair = new Party(first, PartyDistributionType.FINDERS_KEEPERS);
            pair.addPartyMember(next);
            return pair;
        }

        private Channel channelLedBy(Party party) {
            return WorldLoopExtension.callInPass(() -> {
                when(leader.getParty()).thenReturn(party);
                final CommandChannel channel = new CommandChannel(leader);
                final Party other = pair(otherLeader, otherMember);
                final Party last = pair(lastLeader, lastMember);
                channel.addParty(other);
                channel.addParty(last);
                return new Channel(channel, other, last);
            });
        }

        @Test
        void disbandParty_shouldDisbandTheChannel_whenThePartyLedIt() {
            final Party party = partyOfThree();
            final Channel channel = channelLedBy(party);

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                party.disbandParty();
                return List.of(
                        channel.channel().getPartyCount(),
                        channel.other().isInCommandChannel(),
                        channel.last().isInCommandChannel());
            });

            assertThat(actual).containsExactly(0, false, false);
        }

        @Test
        void disbandParty_shouldKeepTheChannelLeader_whenTheLeaderMayLeaveTheParty() {
            final Party party = partyOfThree();
            final Channel channel = channelLedBy(party);
            final ChangedSetting<PartySettings> leaderMayLeave =
                    ChangedSetting.of(GameSettings.PARTY, "outlives-its-leader=true");

            final List<Object> actual;
            try {
                actual = WorldLoopExtension.callInPass(() -> {
                    party.disbandParty();
                    return List.of(
                            channel.channel().getLeader(), channel.channel().getPartyCount());
                });
            } finally {
                leaderMayLeave.close();
            }

            assertThat(actual).containsExactly(leader, 0);
        }

        /** The one left over when a team is divided into parties. */
        @ParameterizedTest
        @EnumSource(names = {"LEFT", "DISCONNECTED"})
        void removePartyMember_shouldTakeThePartyOutOfTheChannel_whenItsOnlyMemberGoes(PartyMessageType type) {
            final Channel channel = channelLedBy(partyOfThree());
            final Player only = player(268_200_031, "Only");
            try (MockedStatic<DomainEvents> events = mockStatic(DomainEvents.class)) {
                final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                    final Party alone = new Party(only, PartyDistributionType.FINDERS_KEEPERS);
                    channel.channel().addParty(alone);
                    alone.removePartyMember(only, type);
                    final boolean isStillThere = channel.channel().getParties().contains(alone);
                    channel.channel().disbandChannel();
                    return List.of(isStillThere, alone.isInCommandChannel(), alone.getMemberCount());
                });

                assertThat(actual).containsExactly(false, false, 0);
                events.verify(() -> DomainEvents.publish(argThat(WITHOUT_A_PLAYER)), never());
            }
        }

        @Test
        void removePartyMember_shouldDisbandTheChannel_whenItsLeaderWasAloneInTheParty() {
            final Channel channel = channelLedBy(
                    WorldLoopExtension.callInPass(() -> new Party(leader, PartyDistributionType.FINDERS_KEEPERS)));

            final int parties = WorldLoopExtension.callInPass(() -> {
                leader.getParty().removePartyMember(leader, PartyMessageType.DISCONNECTED);
                return channel.channel().getPartyCount();
            });

            assertThat(parties).isZero();
        }
    }

    @Nested
    class ChannelLeadership {
        @Test
        void removePartyMember_shouldPassTheChannelToTheNewLeader_whenTheChannelLeaderDisconnects() {
            final Party party = partyOfThree();
            when(leader.getParty()).thenReturn(party);

            final List<Player> actual = WorldLoopExtension.callInPass(() -> {
                final CommandChannel channel = new CommandChannel(leader);
                party.removePartyMember(leader, PartyMessageType.DISCONNECTED);
                return List.of(party.getLeader(), channel.getLeader());
            });

            assertThat(actual).containsExactly(second, second);
        }

        @Test
        void setLeader_shouldPassTheChannelToTheNewLeader_whenTheOldOneLedIt() {
            final Party party = partyOfThree();
            when(leader.getParty()).thenReturn(party);

            final Player actual = WorldLoopExtension.callInPass(() -> {
                final CommandChannel channel = new CommandChannel(leader);
                party.setLeader(third);
                return channel.getLeader();
            });

            assertThat(actual).isSameAs(third);
        }
    }

    @Nested
    class ForEachMember {
        @Test
        void forEachMember_shouldWalkTheMembersAtTheStart_whenTheProcedureChangesTheParty() {
            final Party party = partyOfThree();
            final Player late = player(268_200_004, "Late");

            final List<Player> actual = WorldLoopExtension.callInPass(() -> {
                final List<Player> visited = new ArrayList<>();
                party.forEachMember(member -> {
                    visited.add(member);
                    if (member == leader) {
                        party.addPartyMember(late);
                        party.removePartyMember(second, PartyMessageType.LEFT);
                    }
                    return true;
                });
                return visited;
            });

            assertThat(actual).containsExactly(leader, second, third);
        }

        @Test
        void forEachMember_shouldStop_whenTheProcedureReturnsFalse() {
            final Party party = partyOfThree();

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                final List<Player> visited = new ArrayList<>();
                final boolean completed = party.forEachMember(member -> {
                    visited.add(member);
                    return member != second;
                });
                return List.of(completed, visited);
            });

            assertThat(actual).containsExactly(false, List.of(leader, second));
        }
    }

    @Nested
    class LootChange {
        @Test
        void answerLootChangeRequest_shouldChangeTheDistribution_whenEveryOtherMemberAgrees() {
            final Party party = partyOfThree();

            final PartyDistributionType actual = WorldLoopExtension.callInPass(() -> {
                party.requestLootChange(PartyDistributionType.RANDOM);
                party.answerLootChangeRequest(second, true);
                party.answerLootChangeRequest(third, true);
                return party.getDistributionType();
            });

            assertThat(actual).isEqualTo(PartyDistributionType.RANDOM);
        }

        @Test
        void answerLootChangeRequest_shouldNotCount_theVoteOfTheLeader() {
            final Party party = partyOfThree();

            final PartyDistributionType actual = WorldLoopExtension.callInPass(() -> {
                party.requestLootChange(PartyDistributionType.RANDOM);
                party.answerLootChangeRequest(leader, true);
                party.answerLootChangeRequest(second, true);
                return party.getDistributionType();
            });

            assertThat(actual).isEqualTo(PartyDistributionType.FINDERS_KEEPERS);
        }

        // The last one has not been asked for real: another one has agreed for them and left.
        @Test
        void answerLootChangeRequest_shouldKeepTheDistribution_whenAMemberWhoAgreedHasLeft() {
            final Party party = partyOfThree();

            final PartyDistributionType actual = WorldLoopExtension.callInPass(() -> {
                party.addPartyMember(player(268_200_004, "Fourth"));
                party.requestLootChange(PartyDistributionType.RANDOM);
                party.answerLootChangeRequest(second, true);
                party.removePartyMember(second, PartyMessageType.LEFT);
                party.answerLootChangeRequest(third, true);
                return party.getDistributionType();
            });

            assertThat(actual).isEqualTo(PartyDistributionType.FINDERS_KEEPERS);
        }

        @Test
        void answerLootChangeRequest_shouldKeepTheDistribution_whenTheLeaderHasChanged() {
            final Party party = partyOfThree();

            final PartyDistributionType actual = WorldLoopExtension.callInPass(() -> {
                party.requestLootChange(PartyDistributionType.RANDOM);
                party.answerLootChangeRequest(second, true);
                party.setLeader(second);
                party.answerLootChangeRequest(leader, true);
                return party.getDistributionType();
            });

            assertThat(actual).isEqualTo(PartyDistributionType.FINDERS_KEEPERS);
        }

        @Test
        void answerLootChangeRequest_shouldKeepTheDistribution_whenAMemberRefuses() {
            final Party party = partyOfThree();

            final PartyDistributionType actual = WorldLoopExtension.callInPass(() -> {
                party.requestLootChange(PartyDistributionType.RANDOM);
                party.answerLootChangeRequest(second, true);
                party.answerLootChangeRequest(third, false);
                return party.getDistributionType();
            });

            assertThat(actual).isEqualTo(PartyDistributionType.FINDERS_KEEPERS);
        }
    }
}
