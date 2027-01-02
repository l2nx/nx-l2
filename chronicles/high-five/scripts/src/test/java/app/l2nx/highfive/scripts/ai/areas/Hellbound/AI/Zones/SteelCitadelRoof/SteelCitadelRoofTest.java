/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Zones.SteelCitadelRoof;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.enums.npc.RaidBossStatus;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.raidboss.RaidBossSpawnManager;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SteelCitadelRoofTest {
    // A loop per test: the doors leave their timers scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private static final int DARION = 25603;
    private static final int PILLAR = 18506;
    private static final int GHOST = 32370;
    private static final Location PLACE_OF_THE_PILLAR = new Location(21008, 244000, 11087);

    private final Spawns spawns = mock(Spawns.class);
    private final Death death = mock(Death.class);
    private final RaidBossSpawnManager raidBosses = mock(RaidBossSpawnManager.class);
    private final Map<Integer, Door> doors = new HashMap<>();
    private final List<String> moves = new ArrayList<>();
    private final List<AutoCloseable> bindings = new ArrayList<>();
    private ScriptPlay play;
    private Attackable pillar;

    @BeforeEach
    void setUp() {
        final MockedStatic<Doors> doorMoves = bind(mockStatic(Doors.class));
        doorMoves
                .when(() -> Doors.get(anyInt()))
                .thenAnswer(call -> doors.computeIfAbsent(call.getArgument(0), _ -> mock(Door.class)));
        doorMoves.when(() -> Doors.open(any())).thenAnswer(call -> moves.add("open " + numberOf(call.getArgument(0))));
        doorMoves
                .when(() -> Doors.close(any()))
                .thenAnswer(call -> moves.add("close " + numberOf(call.getArgument(0))));
        bind(mockStatic(RaidBossSpawnManager.class))
                .when(RaidBossSpawnManager::getInstance)
                .thenReturn(raidBosses);
        play = bind(new ScriptPlay(new SteelCitadelRoof(ScriptPlay.timers(), spawns, death)));
        pillar = play.npc(PILLAR);
        when(pillar.getX()).thenReturn(PLACE_OF_THE_PILLAR.getX());
        when(pillar.getY()).thenReturn(PLACE_OF_THE_PILLAR.getY());
        when(pillar.getZ()).thenReturn(PLACE_OF_THE_PILLAR.getZ());
        when(spawns.find(PILLAR)).thenReturn(pillar);
    }

    private <T extends AutoCloseable> T bind(T binding) {
        bindings.add(binding);
        return binding;
    }

    @AfterEach
    void tearDown() throws Exception {
        for (AutoCloseable binding : bindings.reversed()) {
            binding.close();
        }
    }

    private int numberOf(Door door) {
        return doors.entrySet().stream()
                .filter(known -> known.getValue() == door)
                .findFirst()
                .orElseThrow()
                .getKey();
    }

    /** What the doors do second by second, from now on. */
    private Map<Integer, List<String>> movesBySecond() {
        final Map<Integer, List<String>> bySecond = new TreeMap<>();
        for (int second = 0; second <= 15; second++) {
            if (!moves.isEmpty()) {
                bySecond.put(second, List.copyOf(moves));
                moves.clear();
            }
            play.pass(Duration.ofSeconds(1));
        }
        return bySecond;
    }

    private static final Map<Integer, List<String>> SHUT = Map.of(
            0, List.of("close 20250008", "close 20250009"),
            1, List.of("open 20250777", "open 20250778"),
            4, List.of("close 20250004", "close 20250005", "close 20250006", "close 20250007"));
    private static final Map<Integer, List<String>> OPENED = Map.of(
            0, List.of("open 20250004", "open 20250005"),
            2, List.of("open 20250006", "open 20250007"),
            3, List.of("close 20250778"),
            6, List.of("close 20250777"),
            11, List.of("open 20250008", "open 20250009"));

    @ParameterizedTest(name = "the pillar is away: {0}")
    @ValueSource(booleans = {false, true})
    void roof_shouldShut_whenDarionAppears(boolean away) {
        when(spawns.find(PILLAR)).thenReturn(away ? null : pillar);

        play.spawn(play.npc(DARION));

        assertThat(movesBySecond()).isEqualTo(SHUT);
        verify(death, times(away ? 0 : 1)).prevent(pillar);
        verify(death, never()).allow(any());
    }

    @ParameterizedTest(name = "the pillar is away: {0}")
    @ValueSource(booleans = {false, true})
    void roof_shouldOpen_whenDarionIsKilled(boolean away) {
        when(spawns.find(PILLAR)).thenReturn(away ? null : pillar);

        play.kill(play.player(), DARION);

        assertThat(movesBySecond()).isEqualTo(OPENED);
        verify(death, times(away ? 0 : 1)).allow(pillar);
        verify(death, never()).prevent(any());
    }

    @Test
    void roof_shouldBeOpen_whenTheServerStarts() {
        play.start();

        assertThat(movesBySecond()).isEqualTo(OPENED);
    }

    @Test
    void doors_shouldGoOnWithBoth_whenDarionAppearsSecondsAfterTheStart() {
        play.start();
        play.pass(Duration.ofSeconds(1));
        moves.clear();

        play.spawn(play.npc(DARION));

        assertThat(movesBySecond())
                .isEqualTo(Map.of(
                        0, List.of("close 20250008", "close 20250009"),
                        1, List.of("open 20250006", "open 20250007", "open 20250777", "open 20250778"),
                        2, List.of("close 20250778"),
                        4, List.of("close 20250004", "close 20250005", "close 20250006", "close 20250007"),
                        5, List.of("close 20250777"),
                        10, List.of("open 20250008", "open 20250009")));
    }

    @ParameterizedTest
    @EnumSource(RaidBossStatus.class)
    void pillar_shouldBeSafe_whenItComesBackWhileDarionLives(RaidBossStatus status) {
        when(raidBosses.getRaidBossStatusId(DARION)).thenReturn(status);

        play.spawn(pillar);

        verify(death, times(status == RaidBossStatus.ALIVE ? 1 : 0)).prevent(pillar);
    }

    @Test
    void pillar_shouldReleaseItsGhost_for15Minutes() {
        final Attackable ghost = play.npc(GHOST);
        when(spawns.spawn(GHOST, new Location(21038, 243970, 11087))).thenReturn(ghost);

        play.kill(play.player(), pillar);

        play.pass(Duration.ofMinutes(15).minusMillis(1));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofMillis(1));
        verify(spawns).despawn(ghost);
        verifyNoInteractions(death);
    }

    @Test
    void pillar_shouldStandInTheSpawnData_andComeBackAfter20Minutes() throws IOException {
        assertThat(Files.readAllLines(Path.of("data/spawns/Hellbound/Hellbound.xml")))
                .map(String::trim)
                .filteredOn(line -> line.contains("id=\"18506\""))
                .singleElement()
                .asString()
                .startsWith(
                        "<npc id=\"18506\" x=\"21008\" y=\"244000\" z=\"11087\" heading=\"0\" respawnDelay=\"1200\" />");
    }
}
