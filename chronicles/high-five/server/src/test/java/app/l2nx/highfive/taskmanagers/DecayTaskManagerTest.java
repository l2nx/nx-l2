/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.taskmanagers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.character.OfflinePlays;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.custom.OfflinePlayConfig;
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
class DecayTaskManagerTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    @Nested
    class Run {
        @Test
        void run_shouldKeepTheNewDecay_whenTheDecayOfTheCreatureSchedulesItAgain(ManualGameClock clock) {
            final DecayTaskManager manager = WorldLoopExtension.callInPass(DecayTaskManager::new);
            final Creature creature = mock(Creature.class);
            doAnswer(_ -> {
                        manager.add(creature);
                        return null;
                    })
                    .when(creature)
                    .onDecay();
            addAndExpire(clock, manager, creature);

            final long actual = WorldLoopExtension.callInPass(() -> {
                manager.run();
                return manager.getRemainingTime(creature);
            });

            assertThat(actual).isLessThan(Long.MAX_VALUE);
        }

        @Test
        void run_shouldSkipACreature_whenAnEarlierDecayCancelsIt(ManualGameClock clock) {
            final DecayTaskManager manager = WorldLoopExtension.callInPass(DecayTaskManager::new);
            final Creature first = mock(Creature.class);
            final Creature second = mock(Creature.class);
            doAnswer(_ -> {
                        manager.cancel(second);
                        return null;
                    })
                    .when(first)
                    .onDecay();
            addAndExpire(clock, manager, first, second);

            WorldLoopExtension.runInPass(manager::run);

            verify(first).onDecay();
            verify(second, never()).onDecay();
        }

        /** Its body would go with the character out of the game: here a mistake costs somebody their place in a fight. */
        @Test
        void run_shouldLeaveAPlayerInTheGame_whoIsRaisedWhileTheEndOfTheBodyWaitsForItsTurn(ManualGameClock clock) {
            final boolean logsOut = OfflinePlayConfig.OFFLINE_PLAY_LOGOUT_ON_DEATH;
            final DecayTaskManager manager = WorldLoopExtension.callInPass(DecayTaskManager::new);
            final Player raised = mock(Player.class);
            final Player dead = mock(Player.class);
            WorldLoopExtension.runInPass(() -> OfflinePlays.begin(raised));
            WorldLoopExtension.runInPass(() -> OfflinePlays.begin(dead));
            try (BusyMassWork work = new BusyMassWork()) {
                OfflinePlayConfig.OFFLINE_PLAY_LOGOUT_ON_DEATH = true;
                addAndExpire(clock, manager, raised, dead);
                WorldLoopExtension.runInPass(manager::run);

                WorldLoopExtension.runInPass(() -> manager.cancel(raised));
                work.end();
            } finally {
                OfflinePlayConfig.OFFLINE_PLAY_LOGOUT_ON_DEATH = logsOut;
            }

            verify(raised, never()).onDecay();
            verify(dead).onDecay();
        }
    }

    private static void addAndExpire(ManualGameClock clock, DecayTaskManager manager, Creature... creatures) {
        final long remaining = WorldLoopExtension.callInPass(() -> {
            for (Creature creature : creatures) {
                manager.add(creature);
            }

            return manager.getRemainingTime(creatures[0]);
        });
        clock.advance(Duration.ofMillis(remaining + 1));
    }
}
