/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.bosses.DrChaos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.raidboss.BossStatus;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.bosses.StagedBosses;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.ResourceLock;

@ResourceLock(WorldLoopExtension.LOCK)
class DrChaosTest {
    private static final int DOCTOR = 32_033;
    private static final int GOLEM = 25_512;
    private static final Duration FILM = Duration.ofSeconds(17);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final StagedBosses bosses = new StagedBosses(() -> this.play);
    private final Spawns spawns = mock(Spawns.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Speech speech = mock(Speech.class);
    private final Neighbours neighbours = mock(Neighbours.class);
    private final List<Attackable> doctors = new ArrayList<>();
    private final List<Player> guests = new ArrayList<>();
    private ScriptPlay play;

    @BeforeEach
    void setUp() {
        when(spawns.spawn(eq(DOCTOR), any())).thenAnswer(_ -> {
            final Attackable doctor = play.npc(DOCTOR);
            Lives.begin(doctor);
            doctors.add(doctor);
            return doctor;
        });
        doAnswer(call -> {
                    Lives.end(call.<Npc>getArgument(0));
                    return null;
                })
                .when(spawns)
                .despawn(any());
        doAnswer(call -> {
                    List.copyOf(guests).forEach(call.<Consumer<Player>>getArgument(3));
                    return null;
                })
                .when(neighbours)
                .forEach(any(), anyInt(), eq(Player.class), any());
        play = new ScriptPlay(
                new DrChaos(bosses.service, ScriptPlay.timers(), spawns, movements, ai, speech, neighbours));
    }

    @AfterEach
    void close() {
        play.close();
    }

    private Attackable doctor() {
        play.start();
        play.spawn(doctors.getLast());
        return doctors.getLast();
    }

    private void waitForSeconds(int seconds) {
        for (int second = 0; second < seconds; second++) {
            play.pass(Duration.ofSeconds(1));
        }
    }

    @Test
    void patience_shouldEndAfterThirtySecondsOfAGuest_andTheGolemTakesHisPlace() {
        final Attackable doctor = doctor();
        waitForSeconds(5);
        guests.add(play.player());

        waitForSeconds(14);
        verify(speech, never()).say(any(), any());
        waitForSeconds(1);
        verify(speech).say(doctor, NpcStringId.HOW_DARE_YOU_TRESPASS_INTO_MY_TERRITORY_HAVE_YOU_NO_FEAR);
        waitForSeconds(14);
        assertThat(bosses.status).isEqualTo(BossStatus.ALIVE);
        waitForSeconds(1);
        assertThat(bosses.status).isEqualTo(BossStatus.IN_FIGHT);

        play.pass(FILM.minusSeconds(1));
        assertThat(bosses.came).isEmpty();
        play.pass(Duration.ofSeconds(1));
        assertThat(bosses.came).hasSize(1);
        verify(spawns).despawn(doctor);
    }

    @Test
    void patience_shouldEndSoonerWithTwoGuests_andTheDeadDoNotCount() {
        doctor();
        final Player dead = play.player();
        when(dead.isDead()).thenReturn(true);
        guests.addAll(List.of(play.player(), play.player(), dead));

        waitForSeconds(14);
        assertThat(bosses.status).isEqualTo(BossStatus.ALIVE);
        waitForSeconds(1);

        assertThat(bosses.status).isEqualTo(BossStatus.IN_FIGHT);
    }

    @Test
    void talks_shouldUseUpHisPatience() {
        final Attackable doctor = doctor();
        final Player player = play.player();

        for (int talk = 0; (talk < 30) && (bosses.status == BossStatus.ALIVE); talk++) {
            play.firstTalk(player, doctor);
        }

        assertThat(bosses.status).isEqualTo(BossStatus.IN_FIGHT);
        assertThat(play.pagesOf(player))
                .startsWith("32033.html")
                .containsSubsequence("32033.html", "32033-1.html", "32033-2.html");
        final int pages = play.pagesOf(player).size();
        play.firstTalk(player, doctor);
        assertThat(play.pagesOf(player)).as("he has no time any more").hasSize(pages);
    }

    @Test
    void golem_shouldGiveTheDoctorBack_whenNobodyStrikesItForHalfAnHour() {
        final Attackable golem = golemAfterARestart();

        play.pass(Duration.ofMinutes(20));
        play.attack(play.player(), golem, false);
        play.pass(Duration.ofMinutes(30));
        assertThat(doctors).isEmpty();
        play.pass(Duration.ofMinutes(1));

        assertThat(doctors).hasSize(1);
        assertThat(bosses.status).isEqualTo(BossStatus.ALIVE);
        verify(spawns).despawn(golem);
    }

    private Attackable golemAfterARestart() {
        final Location stored = new Location(5, 6, 7);
        when(bosses.service.storedPlace(GOLEM)).thenReturn(stored);
        bosses.status = BossStatus.IN_FIGHT;
        play.start();
        assertThat(bosses.places).containsExactly(stored);
        final Attackable golem = bosses.came.getFirst();
        final Spawn spawn = mock(Spawn.class);
        when(golem.getSpawn()).thenReturn(spawn);
        return golem;
    }

    @Test
    void golem_shouldBeFetched_whenItIsLuredTooFar() {
        final Attackable golem = golemAfterARestart();
        when(golem.calculateDistance2D(any())).thenReturn(10_000.0);
        play.pass(Duration.ofSeconds(10));
        verify(movements, never()).teleport(any(), any());

        when(golem.calculateDistance2D(any())).thenReturn(10_001.0);
        play.pass(Duration.ofSeconds(10));

        verify(ai).forgetHate(golem);
        verify(movements).teleport(eq(golem), any());
    }

    @Test
    void death_shouldKeepHimAwayForTwelveToSixtyWholeHours() {
        final Attackable golem = golemAfterARestart();
        Duration least = Duration.ofDays(365);
        Duration most = Duration.ZERO;
        for (int death = 0; death < 400; death++) {
            play.die(golem);
            final Duration away = bosses.away();
            assertThat(away.toMillis() % Duration.ofHours(1).toMillis()).isZero();
            least = away.compareTo(least) < 0 ? away : least;
            most = away.compareTo(most) > 0 ? away : most;
        }

        assertThat(least).isEqualTo(Duration.ofHours(12));
        assertThat(most).isEqualTo(Duration.ofHours(60));
        assertThat(doctors).isEmpty();
        bosses.comeBack();
        assertThat(doctors).hasSize(1);
        assertThat(bosses.status).isEqualTo(BossStatus.ALIVE);
    }
}
