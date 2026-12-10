/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.taskmanagers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.List;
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
class CreatureFollowTaskManagerTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    @Nested
    class NormalFollowTask {
        @Test
        void run_shouldStopEveryFollow_whenTheCreaturesLoseTheirAi() {
            final CreatureFollowTaskManager manager = WorldLoopExtension.callInPass(CreatureFollowTaskManager::new);
            final Creature first = losingAiAfterTheFirstFollow();
            final Creature second = losingAiAfterTheFirstFollow();
            WorldLoopExtension.runInPass(() -> {
                manager.addNormalFollow(first, 100);
                manager.addNormalFollow(second, 100);
            });

            WorldLoopExtension.passAfter(Duration.ofSeconds(1));

            final List<Boolean> actual = WorldLoopExtension.callInPass(
                    () -> List.of(manager.isFollowing(first), manager.isFollowing(second)));
            assertThat(actual).containsExactly(false, false);
        }
    }

    @Nested
    class AttackFollowTask {
        @Test
        void run_shouldStopEveryFollow_whenTheCreaturesLoseTheirAi() {
            final CreatureFollowTaskManager manager = WorldLoopExtension.callInPass(CreatureFollowTaskManager::new);
            final Creature first = losingAiAfterTheFirstFollow();
            final Creature second = losingAiAfterTheFirstFollow();
            WorldLoopExtension.runInPass(() -> {
                manager.addAttackFollow(first, 100);
                manager.addAttackFollow(second, 100);
            });

            WorldLoopExtension.passAfter(Duration.ofMillis(500));

            final List<Boolean> actual = WorldLoopExtension.callInPass(
                    () -> List.of(manager.isFollowing(first), manager.isFollowing(second)));
            assertThat(actual).containsExactly(false, false);
        }
    }

    // The follow on add finds no target and idles; the task's follow finds no AI and removes the creature.
    private static Creature losingAiAfterTheFirstFollow() {
        final Creature creature = mock(Creature.class);
        when(creature.hasAI()).thenReturn(true, false);
        when(creature.getAI()).thenReturn(mock(CreatureAI.class));
        return creature;
    }
}
