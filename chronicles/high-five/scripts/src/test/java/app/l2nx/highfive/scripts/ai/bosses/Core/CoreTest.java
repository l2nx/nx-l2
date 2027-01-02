/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.bosses.Core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.raidboss.BossStatus;
import app.l2nx.highfive.raidboss.RaidBossSettings;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ServerValuesFixture;
import app.l2nx.highfive.scripts.ai.bosses.StagedBosses;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.ResourceLock;

@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.RAID_BOSS")
class CoreTest {
    private static final int CORE = 29_006;
    private static final int CUBE = 899_099;
    private static final Location PLACE = new Location(17_726, 108_915, -6_480);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final StagedBosses bosses = new StagedBosses(() -> this.play);
    private final Spawns spawns = mock(Spawns.class);
    private final Movements movements = mock(Movements.class);
    private final Speech speech = mock(Speech.class);
    private final ChangedSetting<RaidBossSettings> settings =
            ChangedSetting.of(GameSettings.RAID_BOSS, "core.respawn=60h", "core.respawn-spread=24h");
    private ScriptPlay play;

    @BeforeEach
    void setUp() {
        ServerValuesFixture.startEmpty();
        when(spawns.spawn(eq(CUBE), any())).thenAnswer(_ -> {
            final Npc cube = play.npc(CUBE);
            Lives.begin(cube);
            return cube;
        });
        play = new ScriptPlay(new Core(bosses.service, ScriptPlay.timers(), spawns, movements, speech));
    }

    @AfterEach
    void close() {
        settings.close();
        play.close();
    }

    @Test
    void core_shouldStandWhereItWasSaved_afterARestart() {
        final Location stored = new Location(1, 2, 3, 4);
        when(bosses.service.storedPlace(CORE)).thenReturn(stored);

        play.start();

        assertThat(bosses.places).containsExactly(stored);
        verify(bosses.service).restore(CORE, stored);
    }

    @Test
    void core_shouldStayAwayUntilTheStoredDate_afterARestart() {
        final Instant date = Instant.parse("2027-01-01T00:00:00Z");
        bosses.status = BossStatus.DEAD;
        bosses.comesBack = date;

        play.start();
        assertThat(bosses.came).isEmpty();
        assertThat(bosses.comesBack).isEqualTo(date);

        bosses.comeBack();
        assertThat(bosses.places).containsExactly(PLACE);
        assertThat(bosses.status).isEqualTo(BossStatus.ALIVE);
    }

    @Test
    void death_shouldKeepItAwayForTheTimeOfTheSettings() {
        play.start();
        Duration least = Duration.ofDays(365);
        Duration most = Duration.ZERO;
        for (int death = 0; death < 300; death++) {
            play.die(bosses.came.getLast());
            final Duration away = bosses.away();
            least = away.compareTo(least) < 0 ? away : least;
            most = away.compareTo(most) > 0 ? away : most;
        }

        assertThat(least).isBetween(Duration.ofHours(36), Duration.ofHours(38));
        assertThat(most).isBetween(Duration.ofHours(82), Duration.ofHours(84));
    }

    @Test
    void core_shouldAnnounceTheIntrudersOnce_andTheNextOneAgain() {
        play.start();
        final Attackable core = bosses.came.getFirst();

        play.attack(play.player(), core, false);
        play.attack(play.player(), core, false);
        verify(speech).say(core, NpcStringId.INTRUDER_REMOVAL_SYSTEM_INITIATED);

        when(core.isDead()).thenReturn(true);
        play.die(core);
        play.attack(play.player(), core, false);
        bosses.comeBack();
        final Attackable next = bosses.came.getLast();
        play.attack(play.player(), next, false);
        verify(speech).say(next, NpcStringId.INTRUDER_REMOVAL_SYSTEM_INITIATED);
    }

    @Test
    void cubes_shouldLeadOutForAQuarterOfAnHour() {
        play.start();

        play.die(bosses.came.getFirst());
        verify(spawns, times(2)).spawn(eq(CUBE), any());
        play.pass(Duration.ofMinutes(15).minusSeconds(1));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));

        verify(spawns, times(2)).despawn(any());
    }

    @Test
    void cube_shouldShowWhereItLeads() {
        play.start();
        final var player = play.player();

        play.firstTalk(player, play.npc(CUBE));

        assertThat(play.pagesOf(player)).containsExactly("899099.html");
    }

    /** A game master has put it up. */
    @Test
    void deathOfASecondOne_shouldLeaveTheCoreAlone() {
        play.start();

        play.die(play.npc(CORE));

        assertThat(bosses.status).isEqualTo(BossStatus.ALIVE);
        verify(spawns, never()).spawn(eq(CUBE), any());
    }

    @Test
    void blowAtASecondOne_shouldBeNoIntrusion() {
        play.start();

        play.attack(play.player(), play.npc(CORE), false);
        final Attackable core = bosses.came.getFirst();
        play.attack(play.player(), core, false);

        verify(speech).say(core, NpcStringId.INTRUDER_REMOVAL_SYSTEM_INITIATED);
    }
}
