/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.gracia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GraciaSeedsConfig;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.templates.DoorTemplate;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.logging.RecordedLogs;
import ch.qos.logback.classic.spi.ILoggingEvent;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.apache.commons.lang3.time.DateFormatUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GraciaSeedsConfig")
class SeedOfInfinityTest {
    private static final long NOW = 1_800_000_000_000L;
    private static final long OPEN_DURATION = 24L * 60 * 60 * 1000;

    private final SeedOfInfinity seed = new SeedOfInfinity();
    private final RecordedLogs logs = RecordedLogs.of(SeedOfInfinity.class);

    private MockedStatic<ClockBridge> clock;
    private MockedStatic<DoorData> doors;
    private MockedStatic<ZoneManager> zones;

    @BeforeEach
    void stubWorld() {
        GraciaSeedsFixture.startAnew();
        clock = mockStatic(ClockBridge.class);
        itIs(NOW);
        GraciaSeedsConfig.SOI_CYCLE_DAY = DayOfWeek.MONDAY;
        GraciaSeedsConfig.SOI_CYCLE_HOUR = 12;
        final DoorData doorData = mock(DoorData.class);
        final Door door = mock(Door.class);
        when(door.getTemplate()).thenReturn(mock(DoorTemplate.class));
        when(doorData.getDoor(14240102)).thenReturn(door);
        final ZoneType inside = mock(ZoneType.class);
        when(inside.getPlayersInside()).thenReturn(List.of());
        final ZoneManager zoneData = mock(ZoneManager.class);
        when(zoneData.getZoneById(60010)).thenReturn(inside);
        zones = mockStatic(ZoneManager.class);
        zones.when(ZoneManager::getInstance).thenReturn(zoneData);
        doors = mockStatic(DoorData.class);
        doors.when(DoorData::getInstance).thenReturn(doorData);
    }

    private void itIs(long wallMillis) {
        clock.when(ClockBridge::wallMillis).thenReturn(wallMillis);
        clock.when(ClockBridge::wallClock).thenReturn(Clock.fixed(Instant.ofEpochMilli(wallMillis), ZoneOffset.UTC));
    }

    @AfterEach
    void releaseWorld() {
        logs.close();
        zones.close();
        doors.close();
        clock.close();
    }

    @Nested
    class Opening {
        @Test
        void begin_shouldLogCloseTime_whenSeedOpens() {
            WorldLoopExtension.runInPass(() -> seed.begin(3));

            final String expectedTime = DateFormatUtils.format(NOW + OPEN_DURATION, "dd/MM/yyyy HH:mm:ss");
            assertThat(logs.events())
                    .extracting(ILoggingEvent::getFormattedMessage)
                    .contains("The Seed of Infinity is open until " + expectedTime)
                    .noneMatch(message -> message.contains("1970"));
        }
    }

    @Nested
    class Begin {
        @Test
        void begin_shouldTellTheScripts_once() {
            final List<Object> facts = new ArrayList<>();
            try (MockedStatic<DomainEvents> events = mockStatic(DomainEvents.class)) {
                events.when(() -> DomainEvents.publish(any())).thenAnswer(call -> facts.add(call.getArgument(0)));

                WorldLoopExtension.runInPass(() -> {
                    seed.begin(2);
                    seed.begin(2);
                });
            }

            assertThat(facts).containsExactly(new SeedOfInfinityStageBegan(2));
        }
    }

    @Nested
    class Counters {
        static Stream<Arguments> counters() {
            return Stream.of(
                    arguments(1, 2, named("Cohemenes", (Runnable) new SeedOfInfinity()::countCohemenes)),
                    arguments(2, 3, named("Ekimus", (Runnable) new SeedOfInfinity()::countEkimus)),
                    arguments(4, 5, named("the Hall of Erosion", (Runnable)
                            new SeedOfInfinity()::countDefenceOfErosion)));
        }

        @ParameterizedTest(name = "stage {0}: {2}")
        @MethodSource("counters")
        void counter_shouldEndTheStage_withTheLastOneNeeded(int stage, int next, Runnable counted) {
            GraciaSeedsConfig.SOI_COHEMENES_KILL_COUNT = 3;
            GraciaSeedsConfig.SOI_EKIMUS_KILL_COUNT = 3;
            GraciaSeedsConfig.SOI_EROSION_DEFENCE_COUNT = 3;

            final List<Integer> stages = WorldLoopExtension.callInPass(() -> {
                seed.begin(stage);
                final List<Integer> after = new ArrayList<>();
                for (int i = 0; i < 3; i++) {
                    counted.run();
                    after.add(seed.stage());
                }
                return after;
            });

            assertThat(stages).containsExactly(stage, stage, next);
        }

        @ParameterizedTest(name = "stage {0}: {2}")
        @MethodSource("counters")
        void counter_shouldStandStill_inAnotherStage(int stage, int next, Runnable counted) {
            GraciaSeedsConfig.SOI_COHEMENES_KILL_COUNT = 1;
            GraciaSeedsConfig.SOI_EKIMUS_KILL_COUNT = 1;
            GraciaSeedsConfig.SOI_EROSION_DEFENCE_COUNT = 1;

            final int actual = WorldLoopExtension.callInPass(() -> {
                seed.begin(next);
                counted.run();
                return seed.stage();
            });

            assertThat(actual).isEqualTo(next);
        }
    }

    @Nested
    class Restart {
        @ParameterizedTest(name = "stage {0}")
        @ValueSource(ints = {1, 2, 4, 5})
        void restart_shouldKeepTheStage(int stage) {
            final int actual = WorldLoopExtension.callInPass(() -> {
                seed.begin(stage);
                seed.resume();
                return seed.stage();
            });

            assertThat(actual).isEqualTo(stage);
        }

        @ParameterizedTest(name = "down for {0} hours: stage {1}, open: {2}")
        @CsvSource({"23, 3, true", "25, 4, false"})
        void restart_shouldCloseTheSeed_whenItsDayIsOver(int hours, int stage, boolean open) {
            WorldLoopExtension.runInPass(() -> seed.begin(3));

            itIs(NOW + Duration.ofHours(hours).toMillis());
            WorldLoopExtension.runInPass(seed::resume);

            assertThat(WorldLoopExtension.callInPass(seed::stage)).isEqualTo(stage);
            assertThat(WorldLoopExtension.callInPass(seed::isOpen)).isEqualTo(open);
        }
    }

    /** The seed has been started on a Friday, 15 January 2027, at 8:00. */
    @Nested
    class Cycle {
        private static final Instant BEFORE = Instant.parse("2027-01-18T11:59:59Z");
        private static final Instant AFTER = Instant.parse("2027-01-18T12:00:00Z");

        private int stageAfterARestart(int stage, Instant... starts) {
            WorldLoopExtension.runInPass(() -> {
                seed.resume();
                seed.begin(stage);
            });
            for (Instant start : starts) {
                itIs(start.toEpochMilli());
                WorldLoopExtension.runInPass(seed::resume);
            }
            return WorldLoopExtension.callInPass(seed::stage);
        }

        @ParameterizedTest(name = "stage {0}")
        @ValueSource(ints = {2, 3, 4, 5})
        void cycle_shouldBeginAgain_whenTheServerWasDownAtItsHour(int stage) {
            assertThat(stageAfterARestart(stage, AFTER)).isEqualTo(1);
            assertThat(WorldLoopExtension.callInPass(seed::isOpen)).isFalse();
        }

        @Test
        void cycle_shouldGoOn_beforeItsHour() {
            assertThat(stageAfterARestart(5, BEFORE)).isEqualTo(5);
        }

        @Test
        void cycle_shouldBeginAgainOnce_afterTwoMissedWeeks() {
            assertThat(stageAfterARestart(5, Instant.parse("2027-01-26T08:00:00Z")))
                    .isEqualTo(1);

            WorldLoopExtension.runInPass(() -> seed.begin(2));
            itIs(Instant.parse("2027-02-01T11:00:00Z").toEpochMilli());
            WorldLoopExtension.runInPass(seed::resume);

            assertThat(WorldLoopExtension.callInPass(seed::stage)).isEqualTo(2);
        }

        @Test
        void cycle_shouldKeepWhatIsCounted_inTheFirstStage() {
            GraciaSeedsConfig.SOI_COHEMENES_KILL_COUNT = 10;
            WorldLoopExtension.runInPass(() -> {
                seed.resume();
                seed.countCohemenes();
            });

            itIs(AFTER.toEpochMilli());
            WorldLoopExtension.runInPass(seed::resume);

            assertThat(WorldLoopExtension.callInPass(seed::cohemenesKills)).isEqualTo(1);
        }
    }
}
