/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.SeedOfAnnihilation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.zone.type.EffectZone;
import app.l2nx.highfive.entity.zone.type.ScriptZone;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.script.ServerValuesFixture;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SeedOfAnnihilationTest {
    private static final int[] ZONES = {60_006, 60_007, 60_008};

    private final Map<Integer, EffectZone> zones = new HashMap<>();
    private final Scenes scenes = mock(Scenes.class);
    private final Spawns spawns = mock(Spawns.class);
    private MockedStatic<ZoneManager> zoneManager;

    @BeforeEach
    void setUp() {
        final ZoneManager manager = mock(ZoneManager.class);
        when(manager.getZoneById(anyInt())).thenAnswer(_ -> mock(ScriptZone.class));
        when(manager.getZoneById(anyInt(), eq(EffectZone.class)))
                .thenAnswer(call -> zones.computeIfAbsent(call.getArgument(0), _ -> mock(EffectZone.class)));
        zoneManager = mockStatic(ZoneManager.class);
        zoneManager.when(ZoneManager::getInstance).thenReturn(manager);
        ServerValuesFixture.startEmpty();
    }

    @AfterEach
    void close() {
        zoneManager.close();
    }

    @ParameterizedTest(name = "after {0}: {1}")
    @CsvSource({
        "2026-01-05T12:59, 2026-01-05T13:00",
        "2026-01-05T13:00, 2026-01-12T13:00",
        "2026-01-06T00:00, 2026-01-12T13:00",
        "2026-01-11T23:59, 2026-01-12T13:00"
    })
    void change_shouldBeOnTheNextMonday(LocalDateTime moment, LocalDateTime change) {
        assertThat(SeedOfAnnihilation.changeAfter(moment.atZone(ZoneOffset.UTC)))
                .isEqualTo(change.atZone(ZoneOffset.UTC));
    }

    /** The clock of the test begins on a Monday at noon. */
    @Test
    void blessings_shouldBeDealtAnew_whenMondayComes_andLastUntilThenThroughARestart() {
        try (ScriptPlay play = play()) {
            play.start();
            dealt(1);
            play.pass(Duration.ofMinutes(59));
            dealt(1);
            play.pass(Duration.ofMinutes(1));
            dealt(2);
            play.pass(Duration.ofDays(7));
            dealt(3);
        }

        try (ScriptPlay play = play()) {
            final long buffs = WorldLoopExtension.callInPass(
                    () -> ServerValue.named("SeedOfAnnihilation", "buffsNow").get());
            play.start();
            dealt(4);
            assertThat(WorldLoopExtension.<Long>callInPass(() ->
                            ServerValue.named("SeedOfAnnihilation", "buffsNow").get()))
                    .isEqualTo(buffs);
        }
    }

    private void dealt(int times) {
        for (int zone : ZONES) {
            verify(zones.get(zone), times(times)).clearSkills();
            verify(zones.get(zone), times(times)).addSkill(anyInt(), eq(1));
        }
    }

    private ScriptPlay play() {
        return new ScriptPlay(
                new SeedOfAnnihilation(mock(Casting.class), mock(Movements.class), ScriptPlay.dates(), scenes, spawns));
    }
}
