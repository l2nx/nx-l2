/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.undergroundColiseum.UCTeam;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.world.combat.CreatureDied;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class UndergroundColiseumTest {
    private final Player player = WorldTestObjects.player(1);
    private final UCTeam team = mock(UCTeam.class);

    @Nested
    class EnterArena {
        @Test
        void enterArena_shouldEndTheStayAtThePoint_butNotTheFight() {
            WorldLoopExtension.runInPass(() -> {
                UndergroundColiseum.enterPoint(player, team);
                assertThat(UndergroundColiseum.isAtPoint(player)).isTrue();

                UndergroundColiseum.enterArena(player);

                assertThat(UndergroundColiseum.isAtPoint(player)).isFalse();
                assertThat(UndergroundColiseum.isFighting(player)).isTrue();
            });
        }
    }

    @Nested
    class Leave {
        @Test
        void leave_shouldForgetTheScoreAndTheRegistration() {
            WorldLoopExtension.runInPass(() -> {
                UndergroundColiseum.enterPoint(player, team);
                assertThat(EventPlayers.isRegistered(player)).isTrue();
                UndergroundColiseum.countKill(player);
                UndergroundColiseum.countDeath(player);

                UndergroundColiseum.leave(player);

                assertThat(EventPlayers.isRegistered(player)).isFalse();
                assertThat(UndergroundColiseum.isFighting(player)).isFalse();
                assertThat(UndergroundColiseum.killsOf(player)).isZero();
                assertThat(UndergroundColiseum.deathsOf(player)).isZero();
            });
        }
    }

    @Nested
    class Leaving {
        @Test
        void leaving_shouldTellTheTeam_whenThePlayerIsInAMatch() {
            WorldLoopExtension.runInPass(() -> {
                UndergroundColiseum.enterPoint(player, team);
                new UndergroundColiseum().leaving(player);
            });

            verify(team).onLeave(player);
        }
    }

    @Nested
    class CountKill {
        @Test
        void countKill_shouldKeepWhatWasCountedBeforeTheStart_whenTheMatchStarts() {
            WorldLoopExtension.runInPass(() -> {
                UndergroundColiseum.countKill(player);
                UndergroundColiseum.countDeath(player);
                assertThat(UndergroundColiseum.isFighting(player)).isFalse();

                UndergroundColiseum.enterPoint(player, team);
                UndergroundColiseum.countKill(player);

                assertThat(UndergroundColiseum.killsOf(player)).isEqualTo(2);
                assertThat(UndergroundColiseum.deathsOf(player)).isEqualTo(1);
            });
        }
    }

    @Nested
    class On {
        @Test
        void on_shouldTellTheTeamOfTheDead_whenAPlayerKillsAFighter() {
            final Player killer = WorldTestObjects.player(2);

            WorldLoopExtension.runInPass(() -> {
                UndergroundColiseum.enterPoint(player, team);
                UndergroundColiseum.enterArena(player);
                new UndergroundColiseum().on(new CreatureDied(player, killer));
            });

            verify(team).onKill(player, killer);
        }
    }
}
