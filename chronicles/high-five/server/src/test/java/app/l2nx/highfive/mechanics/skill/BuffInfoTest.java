/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.mechanics.stats.Stats;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.StatSet;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("PlayerConfig")
class BuffInfoTest {
    private static final long TICK_RATIO = 1_000;

    @BeforeEach
    void ids() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
    }

    @Nested
    class OwnershipCheck {
        @ParameterizedTest(name = "{0}")
        @MethodSource("ownerCheckedCalls")
        void ownerCheckedCall_shouldThrow_whenCalledOffTheLoop(Consumer<BuffInfo> call) {
            final BuffInfo info = WorldLoopExtension.callInPass(BuffInfoTest::buffInfo);

            assertThatThrownBy(() -> call.accept(info))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");
        }

        static Stream<Named<Consumer<BuffInfo>>> ownerCheckedCalls() {
            return Stream.of(
                    Named.of("getSkill (accessor)", BuffInfo::getSkill),
                    Named.of("isInUse (accessor)", BuffInfo::isInUse),
                    Named.of("setInUse (accessor)", info -> info.setInUse(false)),
                    Named.of("getEffects", BuffInfo::getEffects),
                    Named.of("hasEffectType", info -> info.hasEffectType(EffectType.BUFF)),
                    Named.of("getTime", BuffInfo::getTime),
                    Named.of("isFinished", BuffInfo::isFinished),
                    Named.of("finishEffects", info -> info.finishEffects(false)));
        }

        @Test
        void toString_shouldAnswer_whenCalledOffTheLoop() {
            final BuffInfo info = WorldLoopExtension.callInPass(BuffInfoTest::buffInfo);

            assertThat(info.toString()).contains("isInUse=true");
        }
    }

    @Nested
    class Effects {
        @Test
        void getEffects_shouldBeReadOnly() {
            final List<AbstractEffect> actual = WorldLoopExtension.callInPass(() -> {
                final BuffInfo info = buffInfo();
                info.addEffect(new TypedEffect());
                return info.getEffects();
            });

            assertThat(actual).hasSize(1);
            assertThatThrownBy(actual::clear).isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void hasEffectType_shouldFindTheTypeOfAnyEffect() {
            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                final BuffInfo info = buffInfo();
                info.addEffect(new TypedEffect());
                return List.of(info.hasEffectType(EffectType.BUFF), info.hasEffectType(EffectType.DEBUFF));
            });

            assertThat(actual).containsExactly(true, false);
        }
    }

    @Nested
    class Appearance {
        @ParameterizedTest(name = "visual effect {0}")
        @ValueSource(booleans = {true, false})
        void buff_shouldChangeTheAppearance_onlyWithAVisualEffect(boolean visual) {
            final Npc npc = mock(Npc.class);
            when(npc.getEffectList()).thenReturn(mock(EffectList.class));
            when(npc.getStats()).thenReturn(new Stats());
            final Skill skill = mock(Skill.class);
            when(skill.getAbnormalType()).thenReturn(AbnormalType.NONE);
            when(skill.hasAbnormalVisualEffects()).thenReturn(visual);

            WorldLoopExtension.runInPass(() -> {
                final BuffInfo info = new BuffInfo(npc, npc, skill);
                info.addEffect(new TypedEffect());
                info.initializeEffects();
                info.finishEffects(true);
            });

            verify(npc, times(visual ? 2 : 0)).updateAbnormalEffect();
        }
    }

    @Nested
    class Ticks {
        private long tickRatio;

        @BeforeEach
        void tickRatio() {
            tickRatio = PlayerConfig.EFFECT_TICK_RATIO;
            PlayerConfig.EFFECT_TICK_RATIO = TICK_RATIO;
        }

        @AfterEach
        void restoreConfig() {
            PlayerConfig.EFFECT_TICK_RATIO = tickRatio;
        }

        private BuffInfo started(TickEffect effect, int seconds) {
            return WorldLoopExtension.callInPass(() -> {
                final BuffInfo created = buffInfo();
                when(created.getSkill().isDebuff()).thenReturn(true);
                created.setAbnormalTime(seconds);
                created.addEffect(effect);
                created.getEffected().getEffectList().add(created);
                return created;
            });
        }

        private static boolean finished(BuffInfo info) {
            return WorldLoopExtension.callInPass(info::isFinished);
        }

        @Test
        void onTimer_shouldEndTheBuffExactlyAtItsEnd_afterTheTickDueThen() {
            final TickEffect effect = new TickEffect();
            final BuffInfo info = started(effect, 3);

            WorldLoopExtension.passAfter(Duration.ofMillis(2_999));
            final boolean finishedEarly = finished(info);
            WorldLoopExtension.passAfter(Duration.ofMillis(1));

            assertThat(finishedEarly).isFalse();
            assertThat(finished(info)).isTrue();
            assertThat(effect.ticks).isEqualTo(3);
        }

        @ParameterizedTest(name = "buff of {0} s in a pass late by {1} s: {2} ticks")
        @CsvSource({"60, 4, 4", "3, 8, 3"})
        void onTimer_shouldApplyTheTicksOwedUpToTheEnd_whenThePassIsLate(int seconds, int late, int expected) {
            final TickEffect effect = new TickEffect();
            final BuffInfo info = started(effect, seconds);

            WorldLoopExtension.passAfter(Duration.ofSeconds(late));

            assertThat(effect.ticks).isEqualTo(expected);
            assertThat(finished(info)).isEqualTo(late > seconds);
        }

        @Test
        void onTimer_shouldNotOvertakeATimerBetweenTwoOwedTicks_whenThePassIsLate() {
            final TickEffect effect = new TickEffect();
            started(effect, 60);
            final int[] ticksBeforeTheCure = new int[1];
            WorldLoopExtension.runInPass(() -> WorldPartition.loop()
                    .schedule(() -> ticksBeforeTheCure[0] = effect.ticks, 1_500, TimeUnit.MILLISECONDS));

            WorldLoopExtension.passAfter(Duration.ofSeconds(4));

            assertThat(ticksBeforeTheCure[0]).isEqualTo(1);
            assertThat(effect.ticks).isEqualTo(4);
        }

        @Test
        void stopTimers_shouldAlsoCoverABuffAddedAfterwards() {
            final TickEffect effect = new TickEffect();
            final BuffInfo info = WorldLoopExtension.callInPass(() -> {
                final BuffInfo created = buffInfo();
                when(created.getSkill().isDebuff()).thenReturn(true);
                created.setAbnormalTime(1);
                created.addEffect(effect);
                created.getEffected().getEffectList().stopTimers();
                created.getEffected().getEffectList().add(created);
                return created;
            });

            WorldLoopExtension.passAfter(Duration.ofSeconds(2));

            assertThat(effect.ticks).isZero();
            assertThat(finished(info)).isFalse();
        }

        @Test
        void onTimer_shouldKeepTickingAndEndTheBuff_whenATickFails() {
            final TickEffect effect = new TickEffect();
            effect.failing = true;
            final BuffInfo info = started(effect, 2);

            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));

            assertThat(effect.ticks).isEqualTo(2);
            assertThat(finished(info)).isTrue();
        }

        @Test
        void onTimer_shouldApplyTheLastTickOfTheOtherEffects_whenOneFailsAtTheEnd() {
            final TickEffect failing = new TickEffect();
            failing.failing = true;
            final TickEffect other = new TickEffect();
            final BuffInfo info = WorldLoopExtension.callInPass(() -> {
                final BuffInfo created = buffInfo();
                when(created.getSkill().isDebuff()).thenReturn(true);
                created.setAbnormalTime(1);
                created.addEffect(failing);
                created.addEffect(other);
                created.getEffected().getEffectList().add(created);
                return created;
            });

            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            WorldLoopExtension.passAfter(Duration.ofMillis(1));

            assertThat(failing.ticks).isEqualTo(1);
            assertThat(other.ticks).isEqualTo(1);
            assertThat(finished(info)).isTrue();
        }

        @Test
        void setAbnormalTime_shouldMoveTheEnd_whenTheBuffRuns() {
            final BuffInfo info = started(new TickEffect(), 60);

            WorldLoopExtension.runInPass(() -> info.setAbnormalTime(2));
            WorldLoopExtension.passAfter(Duration.ofSeconds(2));

            assertThat(finished(info)).isTrue();
        }

        @Test
        void resumeTimer_shouldTickOnTheOldGrid_withoutTheTicksOfTheTimeStopped() {
            final TickEffect effect = new TickEffect();
            final BuffInfo info = started(effect, 0);

            WorldLoopExtension.runInPass(info::stopTimer);
            WorldLoopExtension.passAfter(Duration.ofMillis(5_500));
            final int stopped = effect.ticks;
            WorldLoopExtension.runInPass(info::resumeTimer);
            WorldLoopExtension.passAfter(Duration.ofMillis(499));
            final int beforeTheGrid = effect.ticks;
            WorldLoopExtension.passAfter(Duration.ofMillis(1));

            assertThat(stopped).isZero();
            assertThat(beforeTheGrid).isZero();
            assertThat(effect.ticks).isEqualTo(1);
        }

        @Test
        void initializeEffects_shouldScheduleNoTick_whenAnEarlierStartFinishedTheBuff() {
            final TickEffect later = new TickEffect();
            WorldLoopExtension.runInPass(() -> {
                final BuffInfo info = buffInfo();
                final Skill skill = info.getSkill();
                when(skill.isDebuff()).thenReturn(true);
                info.addEffect(new StartEffect(
                        () -> info.getEffected().getEffectList().stopSkillEffects(SkillFinishType.REMOVED, skill)));
                info.addEffect(later);
                info.getEffected().getEffectList().add(info);
            });

            WorldLoopExtension.passAfter(Duration.ofMillis(3 * TICK_RATIO));

            assertThat(later.ticks).isZero();
        }
    }

    private static BuffInfo buffInfo() {
        final NpcTemplate template = new NpcTemplate(new StatSet(Map.of("id", 20_545, "baseHpMax", 1_000)));
        template.setSkills(Map.of());
        template.setParameters(new StatSet());
        final Creature creature = new Attackable(template);
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(1);
        when(skill.getAbnormalType()).thenReturn(AbnormalType.NONE);
        return new BuffInfo(creature, creature, skill);
    }

    private static final class TypedEffect extends AbstractEffect {
        TypedEffect() {
            super(null, null, new StatSet(Map.of("name", "typed")), null);
        }

        @Override
        public EffectType getEffectType() {
            return EffectType.BUFF;
        }
    }

    private static final class TickEffect extends AbstractEffect {
        private int ticks;
        private boolean failing;

        TickEffect() {
            super(null, null, new StatSet(Map.of("name", "tick", "ticks", 1)), null);
        }

        @Override
        public boolean onActionTime(Creature effector, Creature effected, Skill skill) {
            ticks++;
            if (failing) {
                throw new IllegalStateException("tick failed");
            }
            return true;
        }
    }

    private static final class StartEffect extends AbstractEffect {
        private final Runnable onStart;

        StartEffect(Runnable onStart) {
            super(null, null, new StatSet(Map.of("name", "start")), null);
            this.onStart = onStart;
        }

        @Override
        public void onStart(Creature effector, Creature effected, Skill skill) {
            onStart.run();
        }
    }
}
