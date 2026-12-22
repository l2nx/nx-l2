/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.tasks.creature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.util.ReflectionTestUtils.setField;

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.stat.CreatureStat;
import app.l2nx.highfive.entity.actor.status.CreatureStatus;
import app.l2nx.highfive.mechanics.skill.GroundPoint;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class MagicUseTaskTest {
    private final Creature caster = mock(Creature.class);
    private final WorldObject target = mock(WorldObject.class);

    private MagicUseTask task() {
        return new MagicUseTask(caster, new ArrayList<>(List.of(target)), mock(Skill.class), 500, false);
    }

    @Nested
    class OwnershipCheck {
        @ParameterizedTest(name = "{0}")
        @MethodSource("ownerCheckedCalls")
        void ownerCheckedCall_shouldThrow_whenCalledOffTheLoop(Consumer<MagicUseTask> call) {
            final MagicUseTask task = new MagicUseTask(mock(Creature.class), List.of(), mock(Skill.class), 500, false);

            assertThatThrownBy(() -> call.accept(task))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");
        }

        static Stream<Named<Consumer<MagicUseTask>>> ownerCheckedCalls() {
            return Stream.of(
                    Named.of("getTargets", MagicUseTask::getTargets),
                    Named.of("setTargets", t -> t.setTargets(List.of())),
                    Named.of("dropLostTargets", MagicUseTask::dropLostTargets),
                    Named.of("getSkill (accessor)", MagicUseTask::getSkill),
                    Named.of("getCount (accessor)", MagicUseTask::getCount),
                    Named.of("setCount", t -> t.setCount(1)),
                    Named.of("getSkillTime (accessor)", MagicUseTask::getSkillTime),
                    Named.of("setSkillTime", t -> t.setSkillTime(0)),
                    Named.of("getPhase (accessor)", MagicUseTask::getPhase),
                    Named.of("setPhase", t -> t.setPhase(2)),
                    Named.of("isSimultaneous (accessor)", MagicUseTask::isSimultaneous),
                    Named.of("run", MagicUseTask::run));
        }
    }

    @Nested
    class GetTargets {
        @Test
        void getTargets_shouldBeReadOnly() {
            final MagicUseTask task = task();

            final List<WorldObject> actual = WorldLoopExtension.callInPass(task::getTargets);

            assertThat(actual).containsExactly(target);
            assertThatThrownBy(() -> actual.add(target)).isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void setTargets_shouldReplaceTheTargets_whenGivenNull() {
            final MagicUseTask task = task();

            final List<WorldObject> actual = WorldLoopExtension.callInPass(() -> {
                task.setTargets(null);
                return task.getTargets();
            });

            assertThat(actual).isNull();
        }
    }

    @Nested
    class DropLostTargets {
        @Test
        void dropLostTargets_shouldDropThoseThatLeft_andAnswerTrueWhenNoneIsLeft() {
            final WorldObject other = mock(WorldObject.class);
            when(caster.isInWorldWith(target)).thenReturn(true, false);
            final MagicUseTask task = task();

            WorldLoopExtension.runInPass(() -> {
                task.setTargets(List.of(other, target));
                assertThat(task.dropLostTargets()).isFalse();
                assertThat(task.getTargets()).containsExactly(target);
                assertThat(task.dropLostTargets()).isTrue();
            });
        }

        @Test
        void dropLostTargets_shouldBeFalse_whenTheCastNeverHadAny() {
            final MagicUseTask task = task();

            assertThat(WorldLoopExtension.callInPass(() -> {
                        task.setTargets(List.of());
                        return task.dropLostTargets();
                    }))
                    .isFalse();
        }
    }

    @Nested
    class Landing {
        private final WorldObject other = mock(WorldObject.class);
        private final Skill skill = mock(Skill.class);

        private MagicUseTask land(int phase) {
            return land(phase, false);
        }

        private MagicUseTask land(int phase, boolean simultaneous) {
            doCallRealMethod().when(caster).onMagicLaunchedTimer(any());
            doCallRealMethod().when(caster).onMagicHitTimer(any());
            setField(caster, "stat", mock(CreatureStat.class));
            setField(caster, "status", mock(CreatureStatus.class));
            when(caster.isCastingNow()).thenReturn(true);
            when(caster.isCastingSimultaneouslyNow()).thenReturn(true);
            final MagicUseTask task = new MagicUseTask(caster, List.of(other, target), skill, 500, simultaneous);
            WorldLoopExtension.runInPass(() -> {
                task.setPhase(phase);
                task.run();
            });
            return task;
        }

        @ParameterizedTest(name = "phase {0}, the caster is still there: {1}")
        @CsvSource({"1, true", "1, false", "2, true", "2, false"})
        void run_shouldAbortTheCast_whenTheCasterOrEveryTargetLeftTheWorld(int phase, boolean casterIsThere) {
            when(caster.isSpawned()).thenReturn(casterIsThere);
            when(caster.isInWorldWith(any())).thenReturn(!casterIsThere);

            land(phase);

            verify(caster).setCastingNow(false);
            verify(caster, never()).callSkill(any(), any());
        }

        @ParameterizedTest(name = "phase {0}")
        @CsvSource({"1", "2"})
        void run_shouldLeaveTheMainCastAlone_whenASimultaneousOneFails(int phase) {
            when(caster.isSpawned()).thenReturn(true);

            land(phase, true);

            verify(caster).setCastingSimultaneouslyNow(false);
            verify(caster, never()).setCastingNow(false);
        }

        @Test
        void run_shouldAbortTheCast_whenItsPointOnTheGroundIsOutOfReach() {
            when(caster.isSpawned()).thenReturn(true);
            when(caster.isInWorldWith(any())).thenReturn(true);

            try (MockedStatic<GroundPoint> point = mockStatic(GroundPoint.class)) {
                land(2);
            }

            verify(caster).setCastingNow(false);
            verify(caster, never()).callSkill(any(), any());
        }

        @Test
        void run_shouldHitThoseThatAreLeft_whenOneTargetLeftTheWorld() {
            when(caster.isSpawned()).thenReturn(true);
            when(caster.isInWorldWith(target)).thenReturn(true);

            land(2);

            verify(caster).callSkill(skill, List.of(target));
            verify(caster, never()).setCastingNow(false);
        }
    }

    @Nested
    class Run {
        @ParameterizedTest(name = "phase {0}")
        @CsvSource({"1", "2", "3"})
        void run_shouldCallTheCasterForThePhase(int phase) {
            final MagicUseTask task = task();

            WorldLoopExtension.runInPass(() -> {
                task.setPhase(phase);
                task.run();
            });

            switch (phase) {
                case 1 -> verify(caster).onMagicLaunchedTimer(task);
                case 2 -> verify(caster).onMagicHitTimer(task);
                default -> verify(caster).onMagicFinalizer(task);
            }
        }
    }
}
