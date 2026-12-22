/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.mechanics.undergroundColiseum.UCTeam;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.world.combat.CreatureDied;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class UndergroundColiseumTest {
    private final Player player = WorldTestObjects.player(1);

    @Nested
    class EnterArena {
        @Test
        void enterArena_shouldEndTheStayAtThePoint_butNotTheFight() {
            WorldLoopExtension.runInPass(() -> {
                UndergroundColiseum.enterPoint(player);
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
                UndergroundColiseum.enterPoint(player);
                UndergroundColiseum.countKill(player);
                UndergroundColiseum.countDeath(player);

                UndergroundColiseum.leave(player);

                assertThat(UndergroundColiseum.isFighting(player)).isFalse();
                assertThat(UndergroundColiseum.killsOf(player)).isZero();
                assertThat(UndergroundColiseum.deathsOf(player)).isZero();
            });

            final InOrder order = inOrder(player);
            order.verify(player).setRegisteredOnEvent(true);
            order.verify(player).setRegisteredOnEvent(false);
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

                UndergroundColiseum.enterPoint(player);
                UndergroundColiseum.countKill(player);

                assertThat(UndergroundColiseum.killsOf(player)).isEqualTo(2);
                assertThat(UndergroundColiseum.deathsOf(player)).isEqualTo(1);
            });
        }
    }

    @Nested
    class On {
        @Test
        void on_shouldTellTheTeamOfTheDead_whenAPlayerKillsAMember() {
            final Player killer = WorldTestObjects.player(2);
            final UCTeam team = mock(UCTeam.class);
            final Party party = mock(Party.class);
            when(party.getUCState()).thenReturn(team);
            when(player.getParty()).thenReturn(party);

            WorldLoopExtension.runInPass(() -> new UndergroundColiseum().on(new CreatureDied(player, killer)));

            verify(team).onKill(player, killer);
        }
    }
}
