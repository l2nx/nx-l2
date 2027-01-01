/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.holders.player;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.combat.StandIns;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.duel.view.DuelEnded;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.enums.player.DuelResult;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.status.PlayerStatus;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.groups.PartyMessageType;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.managers.DuelManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.PartyTestObjects;
import app.l2nx.highfive.skill.Cooldowns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class DuelTest {
    private final Player playerA = mock(Player.class, "playerA");
    private final Player playerB = mock(Player.class, "playerB");
    private final Player memberA = mock(Player.class, "memberA");
    private final Player memberB = mock(Player.class, "memberB");
    private final List<Player> teamA = new ArrayList<>(List.of(playerA, memberA));
    private final List<Player> teamB = new ArrayList<>(List.of(playerB, memberB));

    @Nested
    class Start {
        private static List<Boolean> engaged(Player... players) {
            return WorldLoopExtension.callInPass(
                    () -> Stream.of(players).map(Duels::isEngaged).toList());
        }

        @Test
        void duel_shouldReleaseEverybody_whenAPartyFallsApartBeforeTheStart() {
            joinParties();
            WorldLoopExtension.runInPass(() -> new Duel(playerA, playerB, 1, 1));
            assertThat(engaged(playerA, memberA, playerB, memberB)).containsOnly(true);
            when(playerA.getParty()).thenReturn(null);

            WorldLoopExtension.passAfter(Duration.ofSeconds(3));

            assertThat(engaged(playerA, memberA, playerB, memberB)).containsOnly(false);
        }

        @Test
        void savePlayerConditions_shouldCountTheMemberIn_whoJoinedSinceTheAgreement() {
            joinParties();
            final Player joined = mock(Player.class, "joined");
            WorldLoopExtension.runInPass(() -> {
                final Duel duel = new Duel(playerA, playerB, 1, 1);
                teamB.add(joined);
                duel.savePlayerConditions();
            });
            assertThat(engaged(joined)).containsOnly(true);
            when(playerA.getParty()).thenReturn(null);

            WorldLoopExtension.passAfter(Duration.ofSeconds(3));

            assertThat(engaged(joined, playerB)).containsOnly(false);
            verify(joined).teleToLocation(0, 0, 0, 0, 0);
        }

        @Test
        void startDuel_shouldReleaseTheMember_whoLeftThePartySinceTheAgreement() {
            joinParties();

            start(1, () -> teamA.remove(memberA));

            assertThat(engaged(playerA, playerB, memberB)).containsOnly(true);
            assertThat(engaged(memberA)).containsOnly(false);
            verify(memberA).teleToLocation(10, 20, 30, 0, 0);
        }
    }

    @Nested
    class EndCondition {
        @Test
        void checkEndDuelCondition_shouldCancel_whenADuelistLeft() {
            when(playerA.isOnline()).thenReturn(false);
            when(playerB.isOnline()).thenReturn(true);

            final DuelResult actual =
                    WorldLoopExtension.callInPass(() -> new Duel(playerA, playerB, 0, 1).checkEndDuelCondition());

            assertThat(actual).isEqualTo(DuelResult.CANCELED);
        }
    }

    @Nested
    class End {
        private final List<Player> everybody = List.of(playerA, memberA, playerB, memberB);

        @BeforeEach
        void setUp() {
            for (Player duelist : everybody) {
                StandIns.withVitals(duelist);
                when(duelist.getStatus()).thenReturn(mock(PlayerStatus.class));
                when(duelist.getAI()).thenReturn(mock(PlayerAI.class));
                when(duelist.isOnline()).thenReturn(true);
            }
        }

        @ParameterizedTest(name = "the losers surrender: {0}")
        @ValueSource(booleans = {false, true})
        void endDuel_shouldReleaseAFallenMemberOfTheWinners(boolean surrender) {
            joinParties();
            final Duel duel = start(1, () -> {});

            final DuelResult actual = WorldLoopExtension.callInPass(() -> {
                fall(duel, memberA);
                if (surrender) {
                    duel.doSurrender(playerB);
                } else {
                    fall(duel, playerB);
                    fall(duel, memberB);
                }
                return end(duel);
            });

            assertThat(actual).isEqualTo(surrender ? DuelResult.TEAM_2_SURRENDER : DuelResult.TEAM_1_WIN);
            assertReleased(memberA);
        }

        @Test
        void endDuel_shouldReleaseAFallenMember_whoHasStruckSomebodyOutside() {
            joinParties();
            final Duel duel = start(1, () -> {});

            final DuelResult actual = WorldLoopExtension.callInPass(() -> {
                fall(duel, memberA);
                Duels.interrupt(memberA);
                fall(duel, playerA);
                return end(duel);
            });

            assertThat(actual).isEqualTo(DuelResult.TEAM_2_WIN);
            assertReleased(memberA);
        }

        @ParameterizedTest(name = "after the check: {0}")
        @ValueSource(booleans = {false, true})
        void doSurrender_shouldChangeNothing_whenTheDuelIsDecided(boolean checked) {
            when(playerA.isInsideRadius2D(playerB, 1_600)).thenReturn(true);
            final Duel duel = start(0, () -> {});

            final DuelResult actual = WorldLoopExtension.callInPass(() -> {
                fall(duel, playerB);
                duel.setFinished(checked);
                duel.doSurrender(playerA);
                return end(duel);
            });

            assertThat(actual).isEqualTo(DuelResult.TEAM_1_WIN);
            assertReleased(playerB);
        }

        @Test
        void onRemoveFromParty_shouldEndTheDuelForTheMemberAlone() {
            joinParties();
            final Duel duel = start(1, () -> {});

            final List<Team> teams = WorldLoopExtension.callInPass(() -> {
                duel.onLeavingParty(memberA);
                teamA.remove(memberA);
                duel.onRemoveFromParty(memberA);
                return everybody.stream().map(Teams::of).toList();
            });

            assertThat(teams).containsExactly(Team.BLUE, Team.NONE, Team.RED, Team.RED);
            verify(memberA).tell(new DuelEnded(true));
            assertThat(WorldLoopExtension.<DuelResult>callInPass(duel::checkEndDuelCondition))
                    .isEqualTo(DuelResult.CONTINUE);
            for (Player other : List.of(playerA, playerB, memberB)) {
                verify(other, never()).tell(new DuelEnded(true));
            }
        }

        @Test
        void onRemoveFromParty_shouldLetTheOthersWin_whenTheLastWhoStandsLeaves() {
            joinParties();
            final Duel duel = start(1, () -> {});

            final DuelResult actual = WorldLoopExtension.callInPass(() -> {
                fall(duel, playerA);
                duel.onLeavingParty(memberA);
                teamA.remove(memberA);
                duel.onRemoveFromParty(memberA);
                return end(duel);
            });

            assertThat(actual).isEqualTo(DuelResult.TEAM_2_WIN);
            assertReleased(playerA);
        }

        @Test
        void onRemoveFromParty_shouldGoOn_whenSomebodyStandsWhoHasStruckOutside() {
            joinParties();
            final Duel duel = start(1, () -> {});

            final DuelResult actual = WorldLoopExtension.callInPass(() -> {
                Duels.interrupt(playerA);
                duel.onLeavingParty(memberA);
                teamA.remove(memberA);
                duel.onRemoveFromParty(memberA);
                return duel.checkEndDuelCondition();
            });

            assertThat(actual).isEqualTo(DuelResult.CONTINUE);
        }

        @Test
        void onRemoveFromParty_shouldLeaveTheResult_whenOneOfTheWinnersLeaves() {
            joinParties();
            final Duel duel = start(1, () -> {});

            final DuelResult actual = WorldLoopExtension.callInPass(() -> {
                fall(duel, playerB);
                fall(duel, memberB);
                duel.onLeavingParty(memberA);
                teamA.remove(memberA);
                duel.onRemoveFromParty(memberA);
                return end(duel);
            });

            assertThat(actual).isEqualTo(DuelResult.TEAM_1_WIN);
        }

        @Test
        void onRemoveFromParty_shouldEndTheDuelForEverybody_whenALeaderLeaves() {
            joinParties();
            final Player joined = mock(Player.class, "joined");
            when(joined.getPlayerClass()).thenReturn(PlayerClass.WARRIOR);
            when(joined.getStatus()).thenReturn(mock(PlayerStatus.class));
            final Party partyB = playerB.getParty();
            when(joined.getParty()).thenReturn(partyB);
            final Duel duel = start(1, () -> teamB.add(joined));
            final List<Player> fighting = List.of(playerA, memberA, playerB, memberB, joined);

            final List<Team> teams = WorldLoopExtension.callInPass(() -> {
                fall(duel, joined);
                teamA.remove(playerA);
                duel.onRemoveFromParty(playerA);
                end(duel);
                return fighting.stream().map(Teams::of).toList();
            });

            assertThat(teams).containsOnly(Team.NONE);
            assertReleased(joined);
            for (Player duelist : fighting) {
                verify(duelist).tell(new DuelEnded(true));
            }
        }

        @ParameterizedTest(name = "the last one is the leader: {0}, {1}")
        @CsvSource({"false, LEFT", "true, LEFT", "true, DISCONNECTED"})
        void removePartyMember_shouldLetTheOthersWin_whenTheLastWhoStandsBreaksAPartyOfTwoUp(
                boolean isLeader, PartyMessageType type) {
            final Party party = pairUp();
            final Duel duel = start(1, () -> {});
            final Player last = isLeader ? playerA : memberA;
            final Player fallen = isLeader ? memberA : playerA;
            when(last.isOnline()).thenReturn(type != PartyMessageType.DISCONNECTED);

            final DuelResult actual = WorldLoopExtension.callInPass(() -> {
                fall(duel, fallen);
                leave(party, last, type, duel);
                return end(duel);
            });

            assertThat(actual).isEqualTo(DuelResult.TEAM_2_WIN);
            assertReleased(fallen);
            for (Player winner : List.of(playerB, memberB)) {
                verify(winner).teleToLocation(10, 20, 30, 0, 0);
            }
        }

        @Test
        void removePartyMember_shouldCallTheDuelOff_whenSomebodyOfAPartyOfTwoStillStands() {
            final Party party = pairUp();
            final Duel duel = start(1, () -> {});

            final DuelResult actual = WorldLoopExtension.callInPass(() -> {
                fall(duel, memberA);
                leave(party, memberA, PartyMessageType.LEFT, duel);
                return end(duel);
            });

            assertThat(actual).isEqualTo(DuelResult.CANCELED);
        }

        /** The party of the first side is a real one. */
        private Party pairUp() {
            joinParties();
            everybody.forEach(PartyTestObjects::shownInAParty);
            final Party party = WorldLoopExtension.callInPass(() -> {
                final Party pair = new Party(playerA, PartyDistributionType.FINDERS_KEEPERS);
                pair.addPartyMember(memberA);
                return pair;
            });
            for (Player member : teamA) {
                when(member.getPort()).thenReturn(ClientPort.DETACHED);
                when(member.getParty()).thenReturn(party);
                doAnswer(call -> {
                            when(member.getParty()).thenReturn(call.getArgument(0));
                            return null;
                        })
                        .when(member)
                        .setParty(any());
            }
            return party;
        }

        private static void leave(Party party, Player player, PartyMessageType type, Duel duel) {
            final DuelManager duels = mock(DuelManager.class, CALLS_REAL_METHODS);
            doReturn(duel).when(duels).getDuel(anyInt());
            try (MockedStatic<DuelManager> manager = mockStatic(DuelManager.class)) {
                manager.when(DuelManager::getInstance).thenReturn(duels);
                party.removePartyMember(player, type);
            }
        }

        /** As the last blow does it. */
        private static void fall(Duel duel, Player player) {
            Cooldowns.turnSkillsOff(player);
            duel.onPlayerDefeat(player);
        }

        private static DuelResult end(Duel duel) {
            final DuelResult result = duel.checkEndDuelCondition();
            duel.endDuel(result);
            return result;
        }

        private static void assertReleased(Player player) {
            assertThat(WorldLoopExtension.<Boolean>callInPass(() -> Cooldowns.areSkillsOff(player)))
                    .isFalse();
            verify(player.getStatus()).startHpMpRegeneration();
        }
    }

    @Nested
    class Conditions {
        /** The last blow has frozen the loser; the skills of the winner may be off for another reason. */
        @Test
        void restorePlayerConditions_shouldThawTheLoserOnly() {
            for (Player duelist : List.of(playerA, playerB)) {
                when(duelist.getStatus()).thenReturn(mock(PlayerStatus.class));
            }

            final List<Boolean> frozen = WorldLoopExtension.callInPass(() -> {
                final Duel duel = new Duel(playerA, playerB, 0, 1);
                Duels.begin(playerA, 1);
                Duels.begin(playerB, 1);
                duel.onPlayerDefeat(playerA);
                Cooldowns.turnSkillsOff(playerA);
                Cooldowns.turnSkillsOff(playerB);

                duel.restorePlayerConditions(true);
                return List.of(Cooldowns.areSkillsOff(playerA), Cooldowns.areSkillsOff(playerB));
            });

            assertThat(frozen).containsExactly(false, true);
            verify(playerA.getStatus()).startHpMpRegeneration();
        }

        @Test
        void restoreCondition_shouldRemoveTheDebuffsInTheOrderTheyLanded() {
            final Skill first = skill(1002);
            final Skill second = skill(1001);

            StandIns.withVitals(playerA);

            WorldLoopExtension.runInPass(() -> {
                final Duel.PlayerCondition condition = new Duel.PlayerCondition(playerA, false);
                condition.registerDebuff(first);
                condition.registerDebuff(second);
                condition.registerDebuff(first);
                condition.restoreCondition();
            });

            final InOrder order = inOrder(playerA);
            order.verify(playerA).stopSkillEffects(SkillFinishType.REMOVED, 1002);
            order.verify(playerA).stopSkillEffects(SkillFinishType.REMOVED, 1001);
            verify(playerA, times(2)).stopSkillEffects(any(), anyInt());
        }
    }

    private void joinParties() {
        int id = 1;
        for (Player player : List.of(playerA, memberA, playerB, memberB)) {
            when(player.getObjectId()).thenReturn(id++);
            when(player.getX()).thenReturn(10);
            when(player.getY()).thenReturn(20);
            when(player.getZ()).thenReturn(30);
        }
        final Party partyA = party(teamA);
        final Party partyB = party(teamB);
        for (Player member : teamA) {
            when(member.getParty()).thenReturn(partyA);
        }
        for (Player member : teamB) {
            when(member.getParty()).thenReturn(partyB);
        }
    }

    private static Party party(List<Player> members) {
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(members))
                .when(party)
                .collectMembers(any());
        when(party.containsPlayer(any())).thenAnswer(call -> members.contains(call.<Player>getArgument(0)));
        doAnswer(call -> {
                    members.forEach(member -> member.tell(call.<ViewEvent>getArgument(0)));
                    return null;
                })
                .when(party)
                .tell(any(ViewEvent.class));
        return party;
    }

    private Duel start(int partyDuel, Runnable beforeTheStart) {
        final InstanceManager instances = mock(InstanceManager.class);
        when(instances.getInstance(anyInt())).thenReturn(mock(Instance.class));
        for (Player duelist : List.of(playerA, memberA, playerB, memberB)) {
            when(duelist.getPlayerClass()).thenReturn(PlayerClass.WARRIOR);
        }

        return WorldLoopExtension.callInPass(() -> {
            try (MockedStatic<InstanceManager> manager = mockStatic(InstanceManager.class)) {
                manager.when(InstanceManager::getInstance).thenReturn(instances);
                final Duel duel = new Duel(playerA, playerB, partyDuel, 1);
                duel.savePlayerConditions();
                beforeTheStart.run();
                duel.startDuel();
                return duel;
            }
        });
    }

    private static Skill skill(int id) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        return skill;
    }
}
