/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.taskmanagers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.period.DayNightChanged;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class GameTimeTaskManagerTest {
    private static final ZoneId WARSAW = ZoneId.of("Europe/Warsaw");

    // 00:59:59 CET, the last second of a night, on the day the clocks jump from 02:00 to 03:00.
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest(Instant.parse("2026-03-28T23:59:59Z"), WARSAW);

    @Nested
    class IsNightAt {
        @ParameterizedTest(name = "{0} -> night {1}")
        @CsvSource({
            "00:00, true",
            "00:59:59.999, true",
            "01:00, false",
            "03:59:59, false",
            "04:00, true",
            "05:00, false",
            "20:30, true",
            "23:59:59, false"
        })
        void isNightAt_shouldBeTheFirstRealHourOfEveryFour(LocalTime localTime, boolean expected) {
            assertThat(GameTimeTaskManager.isNightAt(localTime)).isEqualTo(expected);
        }
    }

    @Nested
    class NextChangeAt {
        @ParameterizedTest(name = "{0} in {1} -> {2}")
        @CsvSource({
            "2026-01-05T00:30:00Z, UTC, 2026-01-05T01:00:00Z",
            "2026-01-05T01:00:00Z, UTC, 2026-01-05T04:00:00Z",
            "2026-01-05T22:00:00Z, UTC, 2026-01-06T00:00:00Z",
            "2026-03-29T00:30:00Z, Europe/Warsaw, 2026-03-29T02:00:00Z",
            "2026-10-24T23:30:00Z, Europe/Warsaw, 2026-10-25T03:00:00Z",
            "2026-10-25T00:30:00Z, Europe/Warsaw, 2026-10-25T03:00:00Z",
            "2026-10-25T01:30:00Z, Europe/Warsaw, 2026-10-25T03:00:00Z"
        })
        void nextChangeAt_shouldFollowTheLocalTimeOfDay(Instant now, ZoneId zone, Instant expected) {
            final Instant actual = GameTimeTaskManager.nextChangeAt(now.atZone(zone));

            assertThat(actual).isEqualTo(expected);
            assertThat(GameTimeTaskManager.isNightAt(
                            actual.minusMillis(1).atZone(zone).toLocalTime()))
                    .as("night or day flips at the change")
                    .isNotEqualTo(
                            GameTimeTaskManager.isNightAt(actual.atZone(zone).toLocalTime()));
        }
    }

    @Nested
    class Start {
        @Test
        void start_shouldTakeTheNightOfTheLocalTime_andFlipToDayOnce_whenDawnComes() {
            final RecordingManager manager = new RecordingManager();

            WorldLoopExtension.runInPass(manager::start);
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));

            assertThat(WorldLoopExtension.callInPass(manager::isNight)).isFalse();
            assertThat(manager.changes()).containsExactly(true, false);
        }

        @Test
        void start_shouldFlipToNight_atLocalFourInTheMorning_onDaylightSavingDay() {
            // Dawn at 01:00 CET; the clocks jump from 02:00 to 03:00, so 04:00 CEST is two hours later.
            final RecordingManager manager = new RecordingManager();

            WorldLoopExtension.runInPass(manager::start);
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            WorldLoopExtension.passAfter(Duration.ofHours(2).minusSeconds(1));
            final List<Boolean> beforeChange = List.copyOf(manager.changes());
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));

            assertThat(beforeChange).containsExactly(true, false);
            assertThat(manager.changes()).containsExactly(true, false, true);
        }

        @Test
        void start_shouldStillFlipAtTheNextChange_whenAListenerThrows() {
            final RecordingManager manager = new RecordingManager();

            WorldLoopExtension.runInPass(manager::start);
            manager.failNextChange();
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            WorldLoopExtension.passAfter(Duration.ofHours(2));

            assertThat(manager.changes()).containsExactly(true, false, true);
            assertThat(WorldLoopExtension.callInPass(manager::isNight)).isTrue();
        }
    }

    @Nested
    class OnChange {
        private final Skill shadowSense = mock(Skill.class);
        private final Player elf = player(1, Race.DARK_ELF);
        private final Player human = player(2, Race.HUMAN);

        private Player player(int handle, Race race) {
            final Player player = mock(Player.class);
            when(player.getObjectId()).thenReturn(handle);
            when(player.isPlayer()).thenReturn(true);
            when(player.isOnline()).thenReturn(true);
            when(player.getRace()).thenReturn(race);
            when(player.getKnownSkill(CommonSkill.SHADOW_SENSE.getId())).thenReturn(shadowSense);
            when(shadowSense.getId()).thenReturn(CommonSkill.SHADOW_SENSE.getId());
            when(shadowSense.isPassive()).thenReturn(true);
            return player;
        }

        private void inTheWorld(Runnable change) {
            WorldLoopExtension.runInPass(() -> List.of(elf, human).forEach(player -> {
                Skills.add(player, SkillSource.LEARNED, shadowSense);
                World.addObject(player);
            }));
            clearInvocations(shadowSense);
            try {
                change.run();
            } finally {
                WorldLoopExtension.runInPass(() -> List.of(elf, human).forEach(World::removeObject));
            }
        }

        @Test
        void onChange_shouldLetTheDarkElvesFeelTheNight() {
            inTheWorld(() -> WorldLoopExtension.runInPass(() -> new GameTimeTaskManager().start()));

            verify(shadowSense).applyEffects(elf, elf, false, true, false, 0);
            verify(shadowSense, never()).applyEffects(human, human, false, true, false, 0);
        }

        @Test
        void onChange_shouldTellTheWorld_onceForEachChange() {
            final List<Object> told = new ArrayList<>();
            try (MockedStatic<DomainEvents> events = mockStatic(DomainEvents.class)) {
                events.when(() -> DomainEvents.publish(any())).thenAnswer(call -> told.add(call.getArgument(0)));

                WorldLoopExtension.runInPass(() -> new GameTimeTaskManager().start());
                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            }

            assertThat(told).containsExactly(new DayNightChanged(true), new DayNightChanged(false));
        }

        @Test
        void onChange_shouldLeaveTheNightOut_whenTheDayHasComeBeforeItsTurn() {
            final EffectList effects = mock(EffectList.class);
            when(elf.getEffectList()).thenReturn(effects);
            inTheWorld(() -> {
                try (BusyMassWork others = new BusyMassWork()) {
                    final GameTimeTaskManager time = new GameTimeTaskManager();
                    WorldLoopExtension.runInPass(() -> {
                        time.start();
                        ReflectionTestUtils.setField(time, "night", false);
                        time.onChange(false);
                    });
                    others.end();
                }
            });

            verify(shadowSense, never()).applyEffects(elf, elf, false, true, false, 0);
            verify(effects).stopSkillEffects(SkillFinishType.NORMAL, shadowSense);
        }

        @Test
        void onChange_shouldLeaveOutWhoIsGoneBeforeItsTurn() {
            inTheWorld(() -> {
                try (BusyMassWork others = new BusyMassWork()) {
                    WorldLoopExtension.runInPass(() -> new GameTimeTaskManager().start());
                    when(elf.isOnline()).thenReturn(false);
                    others.end();
                }
            });

            verify(shadowSense, never()).applyEffects(elf, elf, false, true, false, 0);
        }
    }

    private static final class RecordingManager extends GameTimeTaskManager {
        private final List<Boolean> changes = new ArrayList<>();
        private boolean failNext;

        @Override
        void onChange(boolean night) {
            changes.add(night);
            if (failNext) {
                failNext = false;
                throw new IllegalStateException("listener failed");
            }
        }

        void failNextChange() {
            failNext = true;
        }

        List<Boolean> changes() {
            return changes;
        }
    }
}
