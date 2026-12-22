/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.duel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.duel.Duels.DuelRefusal;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.actor.status.PlayerStatus;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.fishing.FishingPlayers;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.trade.PrivateStores;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DuelsTest {
    private final Player one = duelist(1);
    private final Player other = duelist(2);

    private static Player duelist(int id) {
        final Player player = WorldTestObjects.player(id);
        when(player.getStatus()).thenReturn(mock(PlayerStatus.class));
        return player;
    }

    @Nested
    class AreInOneDuel {
        @Test
        void areInOneDuel_shouldBeFalse_forTwoPlayersInNoDuelAndInTwoDuels() {
            WorldLoopExtension.runInPass(() -> {
                assertThat(Duels.areInOneDuel(one, other)).isFalse();

                Duels.begin(one, 1);
                Duels.begin(other, 2);
                assertThat(Duels.areInOneDuel(one, other)).isFalse();

                Duels.begin(other, 1);
                assertThat(Duels.areInOneDuel(one, other)).isTrue();
            });
        }
    }

    @Nested
    class Interrupt {
        @Test
        void interrupt_shouldStartNoDuel_whenThePlayerIsInNone() {
            WorldLoopExtension.runInPass(() -> {
                Duels.interrupt(one);

                assertThat(Duels.isInDuel(one)).isFalse();
            });
        }

        @Test
        void interrupt_shouldKeepTheDuelButEndTheFight() {
            WorldLoopExtension.runInPass(() -> {
                Duels.begin(one, 1);
                Duels.interrupt(one);

                assertThat(Duels.duelOf(one)).isEqualTo(1);
                assertThat(Duels.isFighting(one)).isFalse();
            });
        }
    }

    @Nested
    class End {
        @Test
        void end_shouldThawADefeatedDuelist() {
            WorldLoopExtension.runInPass(() -> {
                Duels.begin(one, 1);
                Duels.defeat(one);
                Cooldowns.turnSkillsOff(one);
                Duels.end(one, 1);

                assertThat(Duels.isEngaged(one)).isFalse();
                assertThat(Cooldowns.areSkillsOff(one)).isFalse();
            });

            verify(one.getStatus()).startHpMpRegeneration();
        }

        @Test
        void end_shouldLeaveThePlayerInTheOwnDuel_whenAnotherOneEnds() {
            WorldLoopExtension.runInPass(() -> {
                Duels.begin(one, 1);
                Duels.end(one, 2);

                assertThat(Duels.isFighting(one)).isTrue();
            });
        }

        @Test
        void end_shouldLeaveTheSkillsOfAWinnerAlone() {
            WorldLoopExtension.runInPass(() -> {
                Duels.begin(one, 1);
                Duels.win(one);
                Cooldowns.turnSkillsOff(one);
                Duels.end(one, 1);

                assertThat(Cooldowns.areSkillsOff(one)).isTrue();
            });
        }
    }

    @Nested
    class RefusalOf {
        @Test
        void refusalOf_shouldBeNull_whenNothingIsInTheWay() {
            assertThat(WorldLoopExtension.callInPass(() -> Duels.refusalOf(one)))
                    .isNull();
        }

        @ParameterizedTest(name = "{1}")
        @MethodSource("obstacles")
        void refusalOf_shouldNameWhatIsInTheWay(Consumer<Player> obstacle, DuelRefusal expected) {
            obstacle.accept(one);

            assertThat(WorldLoopExtension.callInPass(() -> Duels.refusalOf(one)))
                    .isEqualTo(expected);
        }

        static Stream<Arguments> obstacles() {
            return Stream.of(
                    obstacle(player -> when(player.isInCombat()).thenReturn(true), DuelRefusal.IN_BATTLE),
                    obstacle(player -> when(player.getMaxHp()).thenReturn(100), DuelRefusal.HP_OR_MP_BELOW_HALF),
                    obstacle(
                            player -> WorldLoopExtension.runInPass(() -> Duels.agree(player)),
                            DuelRefusal.ALREADY_IN_A_DUEL),
                    obstacle(player -> when(player.isInOlympiadMode()).thenReturn(true), DuelRefusal.IN_THE_OLYMPIAD),
                    obstacle(
                            player -> when(player.isCursedWeaponEquipped()).thenReturn(true),
                            DuelRefusal.HOLDS_A_CURSED_WEAPON),
                    obstacle(
                            player -> WorldLoopExtension.runInPass(
                                    () -> PrivateStores.open(player, PrivateStoreType.SELL)),
                            DuelRefusal.IN_A_PRIVATE_STORE),
                    obstacle(player -> when(player.isMounted()).thenReturn(true), DuelRefusal.RIDING),
                    obstacle(
                            player -> WorldLoopExtension.runInPass(() -> FishingPlayers.startFishing(player)),
                            DuelRefusal.FISHING),
                    obstacle(
                            player -> when(player.isInsideZone(ZoneId.NO_PVP)).thenReturn(true),
                            DuelRefusal.PROHIBITED_AREA));
        }

        private static Arguments obstacle(Consumer<Player> obstacle, DuelRefusal refusal) {
            return Arguments.of(obstacle, refusal);
        }
    }
}
