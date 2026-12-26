/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.NPC.Shadai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.ResourceLock;

/** The clock begins at midnight of the game: it is night for an hour, then day for three. */
@ResourceLock(WorldLoopExtension.LOCK)
class ShadaiTest {
    private static final int SHADAI = 32_347;
    private static final Location DAY = new Location(16_882, 238_952, 9_776);
    private static final Location NIGHT = new Location(9_064, 253_037, -1_928);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Movements movements = mock(Movements.class);
    private final Spawns spawns = mock(Spawns.class);
    private final List<Location> spawnPoints = new ArrayList<>();
    private final List<Location> moves = new ArrayList<>();
    private int x = DAY.getX();
    private ScriptPlay play;
    private Npc shadai;

    @BeforeEach
    void shadaiAppearsAtNightWhereHeStandsByDay() {
        play = new ScriptPlay(new Shadai(movements, spawns, ScriptPlay.timers()));
        shadai = play.npc(SHADAI);
        when(shadai.getX()).thenAnswer(_ -> x);
        doAnswer(call -> {
                    spawnPoints.add(call.getArgument(1));
                    return null;
                })
                .when(spawns)
                .moveSpawnPoint(eq(shadai), any());
        doAnswer(call -> {
                    final Location place = call.getArgument(1);
                    x = place.getX();
                    moves.add(place);
                    return null;
                })
                .when(movements)
                .teleport(eq(shadai), any());
        appear();
    }

    @AfterEach
    void closeStatics() {
        play.close();
    }

    @Test
    void shadai_shouldStayWhereHeAppeared_forAMinute() {
        play.pass(Duration.ofSeconds(59));
        assertThat(moves).isEmpty();

        play.pass(Duration.ofSeconds(1));
        assertThat(moves).containsExactly(NIGHT);
    }

    @Test
    void shadai_shouldChangeHisPlace_onlyWithDayAndNight() {
        passMinutes(59);
        assertThat(moves).containsExactly(NIGHT);

        passMinutes(1);
        assertThat(moves).containsExactly(NIGHT, DAY);

        passMinutes(179);
        assertThat(moves).containsExactly(NIGHT, DAY);

        passMinutes(1);
        assertThat(moves).containsExactly(NIGHT, DAY, NIGHT);
        assertThat(spawnPoints).isEqualTo(moves);
    }

    @Test
    void shadai_shouldNotBeMoved_onceHeIsGone() {
        disappear();

        passMinutes(2);

        assertThat(moves).isEmpty();
    }

    @Test
    void shadai_shouldFollowTheHourAgain_aMinuteAfterHisRespawn() {
        passMinutes(1);
        disappear();
        play.pass(Duration.ofSeconds(30));
        x = DAY.getX();
        appear();

        play.pass(Duration.ofSeconds(59));
        assertThat(moves).containsExactly(NIGHT);

        play.pass(Duration.ofSeconds(1));
        assertThat(moves).containsExactly(NIGHT, NIGHT);
    }

    private void appear() {
        WorldLoopExtension.runInPass(() -> Lives.begin(shadai));
        play.spawn(shadai);
    }

    private void disappear() {
        WorldLoopExtension.runInPass(() -> Lives.end(shadai));
    }

    private void passMinutes(int minutes) {
        for (int minute = 0; minute < minutes; minute++) {
            play.pass(Duration.ofMinutes(1));
        }
    }
}
