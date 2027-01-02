/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.ForestOfTheDead;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.period.DayNightChanged;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class EilhalderVonHellmannTest {
    // A loop per test: a morning in which he fights leaves a timer scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private static final int EILHALDER = 25328;
    private static final Location PLACE = new Location(59090, -42188, -3003);

    private final Spawns spawns = mock(Spawns.class);
    private ScriptPlay play;
    private Attackable eilhalder;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new EilhalderVonHellmann(ScriptPlay.timers(), spawns));
        eilhalder = play.npc(EILHALDER);
        when(spawns.spawn(anyInt(), any())).thenReturn(eilhalder);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @Test
    void night_shouldBringHim() {
        nightFalls();

        verify(spawns).spawn(EILHALDER, PLACE);
    }

    /** The clock of the test begins at midnight of the game: it is night for an hour. */
    @Test
    void start_shouldBringHim_atNight() {
        play.start();

        verify(spawns).spawn(EILHALDER, PLACE);
    }

    @Test
    void start_shouldBringNobody_byDay() {
        play.pass(Duration.ofHours(1));

        play.start();

        verify(spawns, never()).spawn(anyInt(), any());
    }

    @Test
    void night_shouldBringNobody_whileHeStandsThere() {
        stands();

        nightFalls();

        verify(spawns, never()).spawn(anyInt(), any());
    }

    @Test
    void night_shouldBringHim_whenOnlyHisBodyLiesThere() {
        stands();
        when(eilhalder.isDead()).thenReturn(true);

        nightFalls();

        verify(spawns).spawn(EILHALDER, PLACE);
    }

    @Test
    void day_shouldSendHimAway() {
        stands();

        dayBreaks();

        verify(spawns).despawn(eilhalder);
    }

    @Test
    void day_shouldChangeNothing_whenHeIsNotThere() {
        dayBreaks();

        verify(spawns, never()).despawn(any());
    }

    /** He is asked every half a minute. */
    @Test
    void day_shouldSendHimAway_onceHisFightIsOver() {
        stands();
        when(eilhalder.isInCombat()).thenReturn(true);
        dayBreaks();
        play.pass(Duration.ofSeconds(30));
        play.pass(Duration.ofSeconds(1));
        when(eilhalder.isInCombat()).thenReturn(false);
        play.pass(Duration.ofSeconds(28));
        verify(spawns, never()).despawn(eilhalder);

        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(eilhalder);

        play.pass(Duration.ofMinutes(1));
        verify(spawns, times(1)).despawn(eilhalder);
    }

    private void stands() {
        when(spawns.find(EILHALDER)).thenReturn(eilhalder);
    }

    private void nightFalls() {
        play.happens(new DayNightChanged(true));
    }

    private void dayBreaks() {
        play.happens(new DayNightChanged(false));
    }
}
