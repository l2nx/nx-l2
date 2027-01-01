/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.EnergySeeds;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.gracia.GraciaSeedsFixture;
import app.l2nx.highfive.gracia.SeedOfInfinityStageBegan;
import app.l2nx.highfive.managers.SeedOfDestructionManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.mockito.stubbing.Answer;
import org.springframework.test.util.ReflectionTestUtils;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class EnergySeedsTest {
    private static final int FIRST_ENERGY_SEED = 18_678;
    private static final int LAST_ENERGY_SEED = 18_683;
    private static final int STABILIZED_SEED = 32_542;
    private static final int CENTER_TUMOR = 32_547;
    private static final int ALL = 116 + 22 + 1;
    private static final int SEED_OF_DESTRUCTION = 60_009;
    private static final int ATTACKED = 1;
    private static final int OPEN = 2;

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final List<Integer> standing = new ArrayList<>();
    private final Map<Npc, List<Integer>> places = new LinkedHashMap<>();
    private MockedStatic<Quest> spawning;
    private EnergySeeds script;

    @BeforeEach
    void setUp() {
        spawning = mockStatic(Quest.class, CALLS_REAL_METHODS);
        final Answer<Npc> spawn = call -> {
            final Integer npcId = call.getArgument(0);
            final Npc npc = mock(Npc.class);
            doAnswer(_ -> {
                        places.remove(npc);
                        return standing.remove(npcId);
                    })
                    .when(npc)
                    .deleteMe();
            standing.add(npcId);
            places.put(
                    npc,
                    call.getArgument(1) instanceof Location place
                            ? List.of(place.getX(), place.getY(), place.getZ())
                            : List.of(call.getArgument(1), call.getArgument(2), call.getArgument(3)));
            return npc;
        };
        spawning.when(() -> Quest.addSpawn(anyInt(), any(Location.class), anyBoolean(), anyLong()))
                .thenAnswer(spawn);
        spawning.when(() -> Quest.addSpawn(anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(spawn);
        script = mock(EnergySeeds.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(script, "openSeed", new EnergySeeds.OpenSeed());
        ReflectionTestUtils.invokeMethod(script, "addSpawnsToList");
    }

    @AfterEach
    void closeStatics() {
        // What stands is remembered in a static field.
        stage(4);
        spawning.close();
    }

    private void stage(int stage) {
        GraciaSeedsFixture.infinityIsAt(stage);
        WorldLoopExtension.runInPass(() -> script.onStage(new SeedOfInfinityStageBegan(stage)));
    }

    private static void passes(int count) {
        for (int i = 0; i < count; i++) {
            LOOP.passAfter(Duration.ofMillis(10));
        }
    }

    @Test
    void openSeed_shouldHaveItsEnergySeeds_untilItCloses() {
        stage(3);
        passes(3);
        assertThat(standing.stream().filter(id -> (id >= FIRST_ENERGY_SEED) && (id <= LAST_ENERGY_SEED)))
                .hasSize(116);
        assertThat(standing.stream().filter(id -> id == STABILIZED_SEED)).hasSize(22);
        assertThat(standing.stream().filter(id -> id == CENTER_TUMOR)).hasSize(1);

        stage(4);
        passes(3);

        assertThat(standing).isEmpty();
    }

    // Each look at the clock is a millisecond later, and an interval has five of them.
    private static void fillInPortions() {
        final long[] now = new long[1];
        WorldLoopExtension.runInPass(() -> MassWork.swap(new MassWork(() -> now[0] += 1_000_000)));
    }

    @Test
    void openSeed_shouldHaveOneAtEachPlace_whenItOpensAgainBeforeAllHaveAppeared() {
        fillInPortions();
        stage(3);
        passes(5);

        stage(4);
        stage(3);
        passes(400);

        assertThat(standing).hasSize(ALL);
        assertThat(places.values()).doesNotHaveDuplicates();
    }

    @Test
    void openSeed_shouldHaveOneAtEachPlace_whenItOpensAgainBeforeATakenSeedIsBack() {
        stage(3);
        passes(3);
        final Npc taken = EnergySeeds.spawnedNpcs.keySet().iterator().next();
        WorldLoopExtension.runInPass(() -> {
            taken.deleteMe();
            script.onKill(taken, null, false);
        });
        assertThat(standing).hasSize(ALL - 1);

        stage(4);
        stage(3);
        passes(3);
        // It would be back after 8 to 11 minutes.
        LOOP.passAfter(Duration.ofMinutes(12));
        passes(3);

        assertThat(standing).hasSize(ALL);
        assertThat(places.values()).doesNotHaveDuplicates();
    }

    @Test
    void openSeed_shouldBeFilledInPortions_andStayEmpty_whenItClosesMeanwhile() {
        fillInPortions();
        stage(3);
        passes(5);
        assertThat(standing).hasSizeBetween(1, 60);

        stage(4);
        passes(200);

        assertThat(standing).isEmpty();
    }

    @Test
    void seedOfDestruction_shouldSendAwayInTurnsWhoIsInside_untilItOpensAgain() {
        final Player inside = mock(Player.class);
        final Player inAnInstance = mock(Player.class);
        when(inAnInstance.getInstanceId()).thenReturn(7);
        final Player outside = mock(Player.class);
        final ZoneType zone = mock(ZoneType.class);
        final List<Player> players = List.of(inside, inAnInstance);
        when(zone.getPlayersInside()).thenReturn(players);
        when(zone.isCharacterInZone(any())).thenAnswer(call -> players.contains(call.<Player>getArgument(0)));
        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getZoneById(SEED_OF_DESTRUCTION)).thenReturn(zone);
        final SeedOfDestructionManager seed = mock(SeedOfDestructionManager.class);
        when(seed.getSoDState()).thenReturn(ATTACKED);
        final List<Player> handedOver = new ArrayList<>();
        final List<Predicate<Player>> conditions = new ArrayList<>();
        final List<Consumer<Player>> pieces = new ArrayList<>();

        try (MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class);
                MockedStatic<DoorData> doors = mockStatic(DoorData.class);
                MockedStatic<SeedOfDestructionManager> seeds = mockStatic(SeedOfDestructionManager.class);
                MockedStatic<Parting> partings = mockStatic(Parting.class)) {
            zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
            doors.when(DoorData::getInstance).thenReturn(mock(DoorData.class));
            seeds.when(SeedOfDestructionManager::getInstance).thenReturn(seed);
            partings.when(() -> Parting.sendAwayWithLateOnes(any(), any(), any(), any()))
                    .thenAnswer(call -> {
                        call.<Iterable<Player>>getArgument(1).forEach(handedOver::add);
                        conditions.add(call.getArgument(2));
                        pieces.add(call.getArgument(3));
                        return null;
                    });

            WorldLoopExtension.runInPass(() -> script.onEvent("StopSoDAi", null, null));

            assertThat(handedOver).contains(inside);
            assertThat(conditions).singleElement().satisfies(isStillDue -> {
                assertThat(isStillDue.test(inside)).as("inside").isTrue();
                assertThat(isStillDue.test(inAnInstance)).as("in an instance").isFalse();
                assertThat(isStillDue.test(outside)).as("outside").isFalse();
                when(seed.getSoDState()).thenReturn(OPEN);
                assertThat(isStillDue.test(inside)).as("open again").isFalse();
            });
        }

        verify(inside, never()).teleToLocation(any(Location.class));
        pieces.getFirst().accept(inside);
        verify(inside).teleToLocation(any(Location.class));
    }
}
