/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.gracia;

import static app.l2nx.highfive.entity.zone.ZoneTestObjects.player;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneTestObjects.RecordingZone;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.GRACIA")
class SeedOfDestructionTest {
    private static final long NOW = 1_800_000_000_000L;
    private static final Duration OPEN_FOR = Duration.ofHours(12);
    private static final int KILLS = 3;
    private static final int EDRIC = 32_527;
    private static final int[] DOORS =
            IntStream.rangeClosed(12_240_003, 12_240_031).toArray();

    // A loop per test: a seed that was opened leaves its timer behind.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Spawns spawns = mock(Spawns.class);
    private final SeedOfDestruction seed = new SeedOfDestruction(spawns);
    /** What has happened, in this order. */
    private final List<String> events = new ArrayList<>();

    private final List<AutoCloseable> bindings = new ArrayList<>();
    private MockedStatic<ClockBridge> clock;
    private ZoneType inside;

    @BeforeEach
    void stubWorld() {
        GraciaSeedsFixture.startAnew();
        bindings.add(ChangedSetting.of(
                GameSettings.GRACIA, "destruction.tiat-kills=" + KILLS, "destruction.open-for=" + OPEN_FOR));
        clock = mockStatic(ClockBridge.class);
        bindings.add(clock);
        itIs(NOW);
        stubEdric();
        stubTheDoors();
        inside = WorldLoopExtension.callInPass(() -> new RecordingZone(60_009));
        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getZoneById(60_009)).thenReturn(inside);
        final MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class);
        bindings.add(zoneManager);
        zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
        final MockedStatic<DomainEvents> facts = mockStatic(DomainEvents.class);
        bindings.add(facts);
        facts.when(() -> DomainEvents.publish(any()))
                .thenAnswer(call -> events.add(call.getArgument(0) + " at the stored stage " + stored().stage()));
    }

    private void stubEdric() {
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            final Npc edric = mock(Npc.class);
            when(spawns.find(EDRIC)).thenReturn(edric);
            events.add("Edric comes");
            return edric;
        });
        doAnswer(_ -> {
                    when(spawns.find(EDRIC)).thenReturn(null);
                    return events.add("Edric goes");
                })
                .when(spawns)
                .despawn(any());
    }

    private void stubTheDoors() {
        final MockedStatic<Doors> doors = mockStatic(Doors.class);
        bindings.add(doors);
        for (int id : DOORS) {
            final Door door = mock(Door.class);
            when(door.getId()).thenReturn(id);
            doors.when(() -> Doors.get(id)).thenReturn(door);
        }
        doors.when(() -> Doors.open(any()))
                .thenAnswer(
                        call -> events.add("open " + call.<Door>getArgument(0).getId()));
        doors.when(() -> Doors.close(any()))
                .thenAnswer(
                        call -> events.add("shut " + call.<Door>getArgument(0).getId()));
    }

    private void itIs(long wallMillis) {
        clock.when(ClockBridge::wallMillis).thenReturn(wallMillis);
    }

    @AfterEach
    void releaseWorld() throws Exception {
        for (AutoCloseable binding : bindings.reversed()) {
            binding.close();
        }
    }

    private static SeedState stored() {
        return GraciaSeeds.of(GraciaSeed.DESTRUCTION);
    }

    private void assertStored(int stage, int kills, long beganAt) {
        assertThat(WorldLoopExtension.callInPass(SeedOfDestructionTest::stored))
                .isEqualTo(new SeedState(stage, kills, beganAt, 0));
    }

    private void slayTiat(int times) {
        for (int kill = 0; kill < times; kill++) {
            WorldLoopExtension.runInPass(seed::countTiat);
        }
    }

    private static List<String> moved(String how) {
        return IntStream.of(DOORS).mapToObj(door -> how + " " + door).toList();
    }

    private static List<String> inOrder(String first, List<String> doors, String last) {
        final List<String> all = new ArrayList<>(List.of(first));
        all.addAll(doors);
        all.add(last);
        return all;
    }

    @Nested
    class Opening {
        @Test
        void kill_shouldOnlyCount_beforeTheLastOneNeeded() {
            slayTiat(KILLS - 1);

            assertStored(1, KILLS - 1, 0);
            assertThat(events).isEmpty();
        }

        @Test
        void lastKill_shouldOpenTheSeed_andTellOfItWhenAllIsDone() {
            slayTiat(KILLS);

            assertStored(2, KILLS, NOW);
            assertThat(events)
                    .containsExactlyElementsOf(inOrder(
                            "Edric comes",
                            moved("open"),
                            "SeedOfDestructionStageBegan[stage=2] at the stored stage 2"));
            verify(spawns).spawn(EDRIC, new Location(-248_525, 250_048, 4_307, 24_576));
            WorldLoopExtension.runInPass(() -> {
                assertThat(seed.isOpen()).isTrue();
                assertThat(seed.closesAt()).isEqualTo(NOW + OPEN_FOR.toMillis());
                assertThat(seed.tiatKills()).isEqualTo(KILLS);
            });
        }

        @Test
        void kill_shouldCountNothing_whileTheSeedIsOpen() {
            slayTiat(KILLS);
            events.clear();

            slayTiat(1);

            assertStored(2, KILLS, NOW);
            assertThat(events).isEmpty();
        }
    }

    @Nested
    class Closing {
        private final Player hunter = player(268_600_301);

        @BeforeEach
        void openTheSeed() {
            slayTiat(KILLS);
            WorldLoopExtension.runInPass(() -> inside.revalidateInZone(hunter));
            events.clear();
            WorldLoopExtension.passAfter(OPEN_FOR.minusMillis(1));
        }

        private void timeIsOver() {
            itIs(NOW + OPEN_FOR.toMillis());
            WorldLoopExtension.passAfter(Duration.ofMillis(1));
        }

        private static void verifySentAway(Player player, int times) {
            verify(player, times(times)).teleToLocation(new Location(-248_717, 250_260, 4_337));
        }

        @Test
        void seed_shouldClose_whenItsTimeIsOver() {
            assertThat(events).isEmpty();

            timeIsOver();

            assertStored(1, 0, NOW + OPEN_FOR.toMillis());
            assertThat(events)
                    .containsExactlyElementsOf(inOrder(
                            "Edric goes", moved("shut"), "SeedOfDestructionStageBegan[stage=1] at the stored stage 1"));
            WorldLoopExtension.runInPass(() -> assertThat(seed.closesAt()).isZero());
        }

        @Test
        void close_shouldSendAwayInTurns_whoIsInNoInstance() {
            final Player inInstance = player(268_600_302);
            when(inInstance.getInstanceId()).thenReturn(7);
            WorldLoopExtension.runInPass(() -> inside.revalidateInZone(inInstance));

            try (BusyMassWork others = new BusyMassWork()) {
                timeIsOver();
                verifySentAway(hunter, 0);

                others.end();
            }

            verifySentAway(hunter, 1);
            verifySentAway(inInstance, 0);
        }

        @Test
        void close_shouldSendNobodyAway_whenTheSeedOpensAgainBeforeTheirTurn() {
            try (BusyMassWork others = new BusyMassWork()) {
                timeIsOver();
                slayTiat(KILLS);
                others.end();
            }

            verifySentAway(hunter, 0);
        }
    }

    @Nested
    class Restart {
        private void isStored(int stage, int kills) {
            WorldLoopExtension.runInPass(
                    () -> GraciaSeeds.set(GraciaSeed.DESTRUCTION, new SeedState(stage, kills, NOW, 0)));
        }

        @Test
        void start_shouldKeepTheCount_whileTheSeedIsAttacked() {
            isStored(1, 2);

            WorldLoopExtension.runInPass(seed::resume);

            assertStored(1, 2, NOW);
            assertThat(events).isEmpty();
        }

        @Test
        void start_shouldGoOnWithAnOpenSeed_forTheRestOfItsTime() {
            isStored(2, KILLS);
            itIs(NOW + Duration.ofHours(5).toMillis());

            WorldLoopExtension.runInPass(seed::resume);

            assertStored(2, KILLS, NOW);
            assertThat(events)
                    .containsExactlyInAnyOrderElementsOf(Stream.concat(Stream.of("Edric comes"), moved("open").stream())
                            .toList());
            events.clear();
            WorldLoopExtension.passAfter(Duration.ofHours(7).minusMillis(1));
            assertThat(events).isEmpty();
            WorldLoopExtension.passAfter(Duration.ofMillis(1));
            assertThat(events).last().isEqualTo("SeedOfDestructionStageBegan[stage=1] at the stored stage 1");
        }

        @ParameterizedTest(name = "stage {0} after {1} hours")
        @CsvSource({"2, 12", "2, 50", "3, 1"})
        void start_shouldBeginTheAttackAnew_whenTheTimeIsOverOrTheSeedWouldBeDefended(int stage, int hours) {
            isStored(stage, KILLS);
            final long start = NOW + Duration.ofHours(hours).toMillis();
            itIs(start);

            WorldLoopExtension.runInPass(seed::resume);

            assertStored(1, 0, start);
            assertThat(events).isEmpty();
        }

        @Test
        void start_shouldBringEdricOnce() {
            isStored(2, KILLS);

            WorldLoopExtension.runInPass(seed::resume);
            WorldLoopExtension.runInPass(seed::resume);

            assertThat(events).containsOnlyOnce("Edric comes");
        }
    }

    /** By the command of a game master. */
    @Nested
    class Command {
        private void begin(int stage) {
            WorldLoopExtension.runInPass(() -> seed.begin(stage));
        }

        private void begin(int stage, Duration later) {
            itIs(NOW + later.toMillis());
            begin(stage);
        }

        @Test
        void secondStage_shouldOpenTheSeed_asTheLastKillDoes() {
            slayTiat(1);

            begin(2);

            assertStored(2, 1, NOW);
            assertThat(events)
                    .containsExactlyElementsOf(inOrder(
                            "Edric comes",
                            moved("open"),
                            "SeedOfDestructionStageBegan[stage=2] at the stored stage 2"));
            events.clear();
            WorldLoopExtension.passAfter(OPEN_FOR);
            assertStored(1, 0, NOW);
            assertThat(events).contains("Edric goes", "shut 12240003");
        }

        @ParameterizedTest(name = "stage {0}: {1}")
        @CsvSource({"1, 1, 0", "3, 1, 0", "5, 5, 3"})
        void anotherStage_shouldCloseAnOpenSeed(int stage, int stored, int kills) {
            final Player hunter = player(268_600_303);
            slayTiat(KILLS);
            WorldLoopExtension.runInPass(() -> inside.revalidateInZone(hunter));
            events.clear();

            begin(stage);

            assertStored(stored, kills, NOW);
            assertThat(events)
                    .containsExactlyElementsOf(inOrder(
                            "Edric goes",
                            moved("shut"),
                            "SeedOfDestructionStageBegan[stage=" + stored + "] at the stored stage " + stored));
            verify(hunter).teleToLocation(SeedOfDestruction.BEFORE_THE_GATE);
        }

        @Test
        void firstStage_shouldOnlyBeginTheCountAnew_whileTheSeedIsAttacked() {
            slayTiat(2);

            begin(1);

            assertStored(1, 0, NOW);
            assertThat(events).containsExactly("SeedOfDestructionStageBegan[stage=1] at the stored stage 1");
        }

        @Test
        void fifthStage_shouldBeStored_asOneThatIsNotOpen() {
            begin(5);

            assertStored(5, 0, NOW);
            assertThat(events).containsExactly("SeedOfDestructionStageBegan[stage=5] at the stored stage 5");
            WorldLoopExtension.runInPass(() -> assertThat(seed.isOpen()).isFalse());
        }

        @ParameterizedTest(name = "closed in between: {0}")
        @ValueSource(booleans = {true, false})
        void newOpening_shouldLastForItsOwnTime(boolean closedInBetween) {
            final Duration hour = Duration.ofHours(1);
            begin(2);
            WorldLoopExtension.passAfter(hour);
            if (closedInBetween) {
                begin(1, hour);
            }
            begin(2, hour);
            events.clear();

            WorldLoopExtension.passAfter(OPEN_FOR.minusMillis(1));
            assertThat(events).isEmpty();
            WorldLoopExtension.passAfter(Duration.ofMillis(1));

            assertThat(events)
                    .contains("Edric goes", "shut 12240003")
                    .filteredOn(event -> event.contains("Began"))
                    .hasSize(1);
        }
    }
}
