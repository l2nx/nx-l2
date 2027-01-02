/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.taskmanagers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@Execution(ExecutionMode.SAME_THREAD)
@ExtendWith(ClockBridgeExtension.class)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class AttackStanceTaskManagerTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    @Nested
    class Run {
        @Test
        void run_shouldKeepTheStance_whenTheExpiryCallbackStartsANewOne(ManualGameClock clock) {
            final AttackStanceTaskManager manager = WorldLoopExtension.callInPass(AttackStanceTaskManager::new);
            final Creature creature = creature();
            doAnswer(_ -> {
                        manager.addAttackStanceTask(creature);
                        return null;
                    })
                    .when(creature)
                    .forEachViewerPort(any());
            WorldLoopExtension.runInPass(() -> manager.addAttackStanceTask(creature));
            clock.advance(Duration.ofSeconds(16));

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                manager.run();
                return manager.hasAttackStanceTask(creature);
            });

            assertThat(actual).isTrue();
        }

        @Test
        void run_shouldSkipAStance_whenAnEarlierExpiryRemovesIt(ManualGameClock clock) {
            final AttackStanceTaskManager manager = WorldLoopExtension.callInPass(AttackStanceTaskManager::new);
            final Creature first = creature();
            final Creature second = creature();
            doAnswer(_ -> {
                        manager.removeAttackStanceTask(second);
                        return null;
                    })
                    .when(first)
                    .forEachViewerPort(any());
            WorldLoopExtension.runInPass(() -> {
                manager.addAttackStanceTask(first);
                manager.addAttackStanceTask(second);
            });
            clock.advance(Duration.ofSeconds(16));

            WorldLoopExtension.runInPass(manager::run);

            verify(first.getAI()).setAutoAttacking(false);
            verify(second.getAI(), never()).setAutoAttacking(false);
        }

        @Test
        void run_shouldLeaveWhoStrikesAgainInTheFight_whenItsTurnComesLater(ManualGameClock clock) {
            final AttackStanceTaskManager manager = WorldLoopExtension.callInPass(AttackStanceTaskManager::new);
            final Creature resting = creature();
            final Creature striking = creature();
            WorldLoopExtension.runInPass(() -> {
                manager.addAttackStanceTask(resting);
                manager.addAttackStanceTask(striking);
            });
            clock.advance(Duration.ofSeconds(16));

            try (BusyMassWork work = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> {
                    manager.run();
                    manager.addAttackStanceTask(striking);
                });
                verify(resting.getAI(), never()).setAutoAttacking(false);

                work.end();
            }

            verify(resting.getAI()).setAutoAttacking(false);
            verify(striking.getAI(), never()).setAutoAttacking(false);
        }
    }

    @Test
    void getPlayers_shouldBeThoseInAFight(ManualGameClock clock) {
        final AttackStanceTaskManager manager = WorldLoopExtension.callInPass(AttackStanceTaskManager::new);
        final Player fighting = fighter(mock(Player.class));
        final Player resting = fighter(mock(Player.class));
        WorldLoopExtension.runInPass(() -> {
            manager.addAttackStanceTask(creature());
            manager.addAttackStanceTask(resting);
        });
        clock.advance(Duration.ofSeconds(10));
        WorldLoopExtension.runInPass(() -> manager.addAttackStanceTask(fighting));
        clock.advance(Duration.ofSeconds(6));
        WorldLoopExtension.runInPass(manager::run);

        assertThat(WorldLoopExtension.callInPass(manager::getPlayers)).containsExactly(fighting);
    }

    private static Creature creature() {
        return fighter(mock(Creature.class));
    }

    private static <T extends Creature> T fighter(T creature) {
        final CreatureAI ai = mock(CreatureAI.class);
        when(creature.getAI()).thenReturn(ai);
        return creature;
    }
}
