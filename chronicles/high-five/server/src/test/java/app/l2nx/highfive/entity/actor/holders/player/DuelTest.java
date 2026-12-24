/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.holders.player;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.combat.StandIns;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.DuelResult;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.status.PlayerStatus;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.skill.Cooldowns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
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
                Duels.defeat(playerA);
                Duels.win(playerB);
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

    private static Skill skill(int id) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        return skill;
    }
}
