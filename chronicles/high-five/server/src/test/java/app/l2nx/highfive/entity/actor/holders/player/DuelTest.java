/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.holders.player;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.combat.StandIns;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.DuelResult;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class DuelTest {
    private final Player playerA = mock(Player.class, "playerA");
    private final Player playerB = mock(Player.class, "playerB");

    @Nested
    class OwnershipCheck {
        @ParameterizedTest(name = "{0}")
        @MethodSource("ownerCheckedCalls")
        void ownerCheckedCall_shouldThrow_whenCalledOffTheLoop(Consumer<Duel> call) {
            final Duel duel = WorldLoopExtension.callInPass(() -> new Duel(playerA, playerB, 0, 1));

            assertThatThrownBy(() -> call.accept(duel))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");
        }

        static Stream<Named<Consumer<Duel>>> ownerCheckedCalls() {
            return Stream.of(
                    Named.of("getId", Duel::getId),
                    Named.of("getPlayerA", Duel::getPlayerA),
                    Named.of("getPlayerB", Duel::getPlayerB),
                    Named.of("isPartyDuel", Duel::isPartyDuel),
                    Named.of("setFinished", duel -> duel.setFinished(true)),
                    Named.of("getFinished", Duel::getFinished),
                    Named.of("getDueldInstanceId", Duel::getDueldInstanceId),
                    Named.of("isDuelistInPvp", duel -> duel.isDuelistInPvp(false)),
                    Named.of("startDuel", Duel::startDuel),
                    Named.of("savePlayerConditions", Duel::savePlayerConditions),
                    Named.of("restorePlayerConditions", duel -> duel.restorePlayerConditions(false)),
                    Named.of("getRemainingTime", Duel::getRemainingTime),
                    Named.of("teleportPlayers", Duel::teleportPlayers),
                    Named.of("broadcastToTeam1", duel -> duel.broadcastToTeam1(ActionCancelled.INSTANCE)),
                    Named.of("broadcastToTeam2", duel -> duel.broadcastToTeam2(ActionCancelled.INSTANCE)),
                    Named.of("getWinner", Duel::getWinner),
                    Named.of("getLooser", Duel::getLooser),
                    Named.of("playKneelAnimation", Duel::playKneelAnimation),
                    Named.of("countdown", Duel::countdown),
                    Named.of("endDuel", duel -> duel.endDuel(DuelResult.CANCELED)),
                    Named.of("checkEndDuelCondition", Duel::checkEndDuelCondition),
                    Named.of("doSurrender", duel -> duel.doSurrender(null)),
                    Named.of("onPlayerDefeat", duel -> duel.onPlayerDefeat(null)),
                    Named.of("onRemoveFromParty", duel -> duel.onRemoveFromParty(null)),
                    Named.of("onBuff", duel -> duel.onBuff(null, null)));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("conditionCalls")
        void playerConditionCall_shouldThrow_whenCalledOffTheLoop(Consumer<Duel.PlayerCondition> call) {
            final Duel.PlayerCondition condition = new Duel.PlayerCondition(null, false);

            assertThatThrownBy(() -> call.accept(condition))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");
        }

        static Stream<Named<Consumer<Duel.PlayerCondition>>> conditionCalls() {
            return Stream.of(
                    Named.of("getPlayer", Duel.PlayerCondition::getPlayer),
                    Named.of("restoreCondition", Duel.PlayerCondition::restoreCondition),
                    Named.of("registerDebuff", condition -> condition.registerDebuff(null)),
                    Named.of("teleportBack", Duel.PlayerCondition::teleportBack));
        }
    }

    @Nested
    class Start {
        private final Player memberA = mock(Player.class, "memberA");
        private final Player memberB = mock(Player.class, "memberB");
        private final List<Player> teamA = new ArrayList<>(List.of(playerA, memberA));
        private final List<Player> teamB = new ArrayList<>(List.of(playerB, memberB));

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
            when(playerA.getParty()).thenReturn(partyA);
            when(playerB.getParty()).thenReturn(partyB);
        }

        private static Party party(List<Player> members) {
            final Party party = mock(Party.class);
            doAnswer(call -> call.<List<Player>>getArgument(0).addAll(members))
                    .when(party)
                    .collectMembers(any());
            return party;
        }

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
            for (Player duelist : List.of(playerA, playerB, memberB)) {
                when(duelist.getPlayerClass()).thenReturn(PlayerClass.WARRIOR);
            }
            final InstanceManager instances = mock(InstanceManager.class);
            when(instances.getInstance(anyInt())).thenReturn(mock(Instance.class));

            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<InstanceManager> manager = mockStatic(InstanceManager.class)) {
                    manager.when(InstanceManager::getInstance).thenReturn(instances);
                    final Duel duel = new Duel(playerA, playerB, 1, 1);
                    duel.savePlayerConditions();
                    teamA.remove(memberA);

                    duel.startDuel();
                }
            });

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

        @Test
        void getWinner_shouldAnswerNull_whenTheDuelIsNotFinished() {
            final Player actual = WorldLoopExtension.callInPass(() -> new Duel(playerA, playerB, 0, 1).getWinner());

            assertThat(actual).isNull();
        }
    }

    @Nested
    class Conditions {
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

    private static Skill skill(int id) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        return skill;
    }
}
