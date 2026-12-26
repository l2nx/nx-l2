/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.tasks.npc.trap.TrapUnsummonTask;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class TrapTest {
    private static final int LIFE_TIME = 5_000;

    @BeforeEach
    void ids() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
    }

    @Nested
    class Unsummon {
        @Test
        void unsummon_shouldWaitForTheEndOfTheCast() {
            final Trap trap = mock(Trap.class);
            when(trap.isCastingNow()).thenReturn(true, false);

            WorldLoopExtension.runInPass(new TrapUnsummonTask(trap)::run);
            verify(trap, never()).unSummon();

            WorldLoopExtension.passAfter(Duration.ofMillis(100));
            verify(trap).unSummon();
        }
    }

    @Nested
    class DeleteMe {
        @Test
        void deleteMe_shouldLeaveNoTimerBehind(Loop world) {
            final int before = gameTimers(world);
            final Trap trap = WorldLoopExtension.callInPass(TrapTest::trap);
            assertThat(gameTimers(world)).as("with the trap").isEqualTo(before + 1);

            try (MockedStatic<ZoneManager> zones = mockStatic(ZoneManager.class);
                    MockedStatic<WalkingManager> walking = mockStatic(WalkingManager.class)) {
                zones.when(ZoneManager::getInstance).thenReturn(mock(ZoneManager.class, RETURNS_DEEP_STUBS));
                walking.when(WalkingManager::getInstance).thenReturn(mock(WalkingManager.class));
                WorldLoopExtension.runInPass(trap::deleteMe);
            }

            assertThat(gameTimers(world)).as("after the trap").isEqualTo(before);
        }

        private int gameTimers(Loop world) {
            return WorldLoopExtension.callInPass(
                    () -> world.timers(TimeBase.GAME).size());
        }
    }

    private static Trap trap() {
        final NpcTemplate template = TestNpcs.template();
        template.setParameters(new StatSet(Map.of("trap_skill", new SkillHolder(1, 1))));
        return new Trap(template, 0, LIFE_TIME);
    }
}
