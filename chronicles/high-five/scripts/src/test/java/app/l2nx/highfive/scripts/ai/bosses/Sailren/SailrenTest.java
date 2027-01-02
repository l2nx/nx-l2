/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.bosses.Sailren;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.zone.type.NoRestartZone;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.script.Scene;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.script.ServerValuesFixture;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

/** What the scene of the boot tests does not show: the pages of a refusal, a restart, and beasts from elsewhere. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SailrenTest {
    // A loop per test: a raid leaves its timers scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private static final int STATUE = 32109;
    private static final int VELOCIRAPTOR = 22218;
    private static final int PTEROSAUR = 22199;
    private static final int TYRANNOSAURUS = 22217;
    private static final int SAILREN = 29065;
    private static final int CUBE = 32107;
    private static final int GAZKH = 8784;

    private final Bag bag = new Bag();
    private final Movements movements = mock(Movements.class);
    private final Death death = mock(Death.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Parties parties = mock(Parties.class);
    private final NoRestartZone lair = mock(NoRestartZone.class);
    private final List<Attackable> spawned = new ArrayList<>();
    private MockedStatic<ZoneManager> zones;
    private ScriptPlay play;
    private Player player;
    private Attackable statue;

    @BeforeEach
    void setUp() {
        ServerValuesFixture.startEmpty();
        final ZoneManager manager = mock(ZoneManager.class);
        when(manager.getZoneById(anyInt(), eq(NoRestartZone.class))).thenReturn(lair);
        zones = mockStatic(ZoneManager.class);
        zones.when(ZoneManager::getInstance).thenReturn(manager);
        when(lair.getCharactersInside()).thenReturn(List.of());
        final Scenes scenes = mock(Scenes.class);
        when(scenes.in(any())).thenReturn(mock(Scene.class));
        play = new ScriptPlay(new Sailren(
                ScriptPlay.timers(),
                spawns,
                movements,
                mock(NpcAi.class),
                mock(Casting.class),
                death,
                scenes,
                bag,
                parties));
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            final Attackable npc = play.npc(call.getArgument(0));
            spawned.add(npc);
            return npc;
        });
        statue = play.npc(STATUE);
        player = play.player();
        when(player.getParty()).thenReturn(mock(Party.class));
        when(player.isInsideRadius3D(any(), anyInt())).thenReturn(true);
        when(parties.partyOf(player)).thenReturn(List.of(player));
        when(parties.leadsParty(player)).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        play.close();
        zones.close();
    }

    @ParameterizedTest(name = "party {0}, leader {1}, gazkh {2}")
    @CsvSource({
        "false, true, true, 32109-01.html",
        "true, false, true, 32109-03.html",
        "true, true, false, 32109-02.html"
    })
    void entry_shouldBeRefused(boolean party, boolean leads, boolean gazkh, String page) {
        play.start();
        if (!party) {
            when(player.getParty()).thenReturn(null);
        }
        when(parties.leadsParty(player)).thenReturn(leads);
        if (gazkh) {
            bag.with(GAZKH, 1);
        }

        play.click(player, statue, "ENTER");

        assertThat(play.pagesOf(player)).containsExactly(page);
        verify(movements, never()).teleport(eq(player), any());
    }

    @Test
    void entry_shouldBeRefused_duringARaid() {
        enter();
        bag.with(GAZKH, 1);

        play.click(player, statue, "ENTER");

        assertThat(play.pagesOf(player)).containsExactly("32109-05.html");
        assertThat(bag.count(player, GAZKH)).isOne();
    }

    @Test
    void entry_shouldBeRefused_untilSailrenIsBack() {
        enter();
        play.die(awaitSailren());
        play.pass(Duration.ofMinutes(5));
        bag.with(GAZKH, 1);

        play.click(player, statue, "ENTER");
        assertThat(play.pagesOf(player)).containsExactly("32109-04.html");

        play.pass(Duration.ofMinutes(55));
        play.click(player, statue, "ENTER");
        assertThat(bag.count(player, GAZKH)).isZero();
    }

    @Test
    void entry_shouldBeRefused_whenTheServerStartsBeforeItsReturn() {
        WorldLoopExtension.runInPass(() -> ServerValue.named("Sailren", "comesAt")
                .set(ClockBridge.wallMillis() + Duration.ofMinutes(10).toMillis()));
        play.start();
        bag.with(GAZKH, 1);

        play.click(player, statue, "ENTER");
        assertThat(play.pagesOf(player)).containsExactly("32109-04.html");

        play.pass(Duration.ofMinutes(10));
        play.click(player, statue, "ENTER");
        assertThat(bag.count(player, GAZKH)).isZero();
    }

    /** They live all over the island. */
    @Test
    void raid_shouldNotCountABeast_thatItHasNotBrought() {
        enter();

        play.kill(player, TYRANNOSAURUS);
        play.pass(Duration.ofMinutes(4));

        assertThat(spawned).extracting(Npc::getId).containsOnly(VELOCIRAPTOR);
    }

    @Test
    void raid_shouldHaveFiveMinutesToLeave_howeverLateSailrenDies() {
        enter();
        final Attackable sailren = awaitSailren();
        when(lair.isCharacterInZone(player)).thenReturn(true);
        for (int i = 0; i < 7; i++) {
            play.attack(player, sailren, false);
            play.pass(Duration.ofMinutes(7));
        }
        when(lair.getCharactersInside()).thenReturn(List.of(player));
        play.die(sailren);

        play.pass(Duration.ofMinutes(4));
        verify(movements, never()).toTown(player);
        play.pass(Duration.ofMinutes(1));

        verify(movements).toTown(player);
        assertThat(spawned.getLast().getId()).isEqualTo(CUBE);
    }

    /** The raid looks every two minutes whether ten have passed without a blow. */
    @Test
    void raid_shouldEndAfterTenMinutesWithoutABlow_alsoWhenNobodyIsInTheNest() {
        enter();
        play.pass(Duration.ofMinutes(9));
        bag.with(GAZKH, 1);
        play.click(player, statue, "ENTER");
        assertThat(play.pagesOf(player)).containsExactly("32109-05.html");
        final List<Attackable> beasts = List.copyOf(spawned);
        assertThat(beasts).hasSize(3);
        when(lair.getCharactersInside()).thenReturn(List.copyOf(beasts));

        play.pass(Duration.ofMinutes(3));

        beasts.forEach(beast -> verify(spawns).despawn(beast));
        play.click(player, statue, "ENTER");
        verify(movements, times(2)).teleport(eq(player), any());
    }

    @Test
    void raid_shouldGoOn_whenSomebodyStrikesWithinTheTenMinutes() {
        enter();
        when(lair.isCharacterInZone(player)).thenReturn(true);
        play.pass(Duration.ofMinutes(8));
        play.attack(player, spawned.getFirst(), false);
        bag.with(GAZKH, 1);

        play.pass(Duration.ofMinutes(4));

        play.click(player, statue, "ENTER");
        assertThat(play.pagesOf(player)).containsExactly("32109-05.html");
    }

    private void enter() {
        play.start();
        bag.with(GAZKH, 1);
        play.click(player, statue, "ENTER");
        verify(movements).teleport(eq(player), any());
    }

    @Test
    void sailren_shouldBeOutOfReach_untilItsFilmIsOver() {
        enter();
        final Attackable sailren = awaitSailren();

        play.pass(Duration.ofSeconds(24));
        verify(death).prevent(sailren);
        verify(movements).immobilize(sailren);
        verify(death, never()).allow(sailren);
        play.pass(Duration.ofSeconds(1));

        verify(death).allow(sailren);
        verify(movements).letGo(sailren);
    }

    /** Four minutes: one until the first beasts, three after the last of the others. */
    private Attackable awaitSailren() {
        play.pass(Duration.ofMinutes(1));
        List.copyOf(spawned).forEach(velociraptor -> play.kill(player, velociraptor));
        play.kill(player, spawned.getLast());
        play.kill(player, spawned.getLast());
        play.pass(Duration.ofMinutes(3));
        final Attackable sailren = spawned.stream()
                .filter(npc -> npc.getId() == SAILREN)
                .findFirst()
                .orElseThrow();
        assertThat(spawned).extracting(Npc::getId).contains(PTEROSAUR, TYRANNOSAURUS);
        return sailren;
    }

    /** A game master has put it up. */
    @Test
    void deathOfASecondOne_shouldNeitherEndTheRaidNorKeepTheNextOneOut() {
        play.start();
        play.die(play.npc(SAILREN));
        enter();
        play.die(play.npc(SAILREN));

        bag.with(GAZKH, 1);
        play.click(player, statue, "ENTER");

        assertThat(play.pagesOf(player)).containsExactly("32109-05.html");
        verify(spawns, never()).spawn(eq(CUBE), any());
    }
}
