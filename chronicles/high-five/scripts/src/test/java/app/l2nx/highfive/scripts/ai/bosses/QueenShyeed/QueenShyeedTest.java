/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.bosses.QueenShyeed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.zone.type.EffectZone;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.script.ServerValuesFixture;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ResourceLock(WorldLoopExtension.LOCK)
class QueenShyeedTest {
    private static final int SHYEED = 25_671;
    private static final int MONSTERS = 200_103;
    private static final int PLAYERS = 200_105;

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final EffectZone monsters = mock(EffectZone.class);
    private final EffectZone players = mock(EffectZone.class);
    private final Spawns spawns = mock(Spawns.class);
    /** Those that have come, also when they are gone by now. */
    private final List<Attackable> queens = new ArrayList<>();

    private final List<Npc> sentAway = new ArrayList<>();
    private MockedStatic<ZoneManager> zoneManager;
    private ScriptPlay play;

    @BeforeEach
    void setUp() {
        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getZoneById(anyInt(), eq(EffectZone.class)))
                .thenAnswer(call -> switch (call.<Integer>getArgument(0)) {
                    case MONSTERS -> monsters;
                    case PLAYERS -> players;
                    default -> mock(EffectZone.class);
                });
        zoneManager = mockStatic(ZoneManager.class);
        zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
        ServerValuesFixture.startEmpty();
        when(spawns.spawn(eq(SHYEED), any(Location.class))).thenAnswer(_ -> {
            final Attackable queen = play.npc(SHYEED);
            Lives.begin(queen);
            queens.add(queen);
            return queen;
        });
        doAnswer(call -> sentAway.add(call.getArgument(0))).when(spawns).despawn(any());
        play = new ScriptPlay(new QueenShyeed(spawns, mock(Speech.class), ScriptPlay.timers(), ScriptPlay.dates()));
    }

    @AfterEach
    void close() {
        play.close();
        zoneManager.close();
    }

    @Test
    void queen_shouldStrengthenTheMonsters_whileSheLives() {
        play.start();

        verify(monsters).setEnabled(true);
        verify(players).setEnabled(false);
    }

    @Test
    void queen_shouldStayAway_untilTheDateThatOutlivesARestart() {
        WorldLoopExtension.runInPass(() -> ServerValue.named("QueenShyeed", "comesAt")
                .set(ClockBridge.wallMillis() + Duration.ofHours(1).toMillis()));

        play.start();
        assertThat(queens).isEmpty();
        verify(monsters, never()).setEnabled(true);

        play.pass(Duration.ofHours(1));
        assertThat(queens).hasSize(1);
    }

    @Test
    void death_shouldGiveHerStrengthToThePlayers_untilTheNextQueen() {
        play.start();
        clearInvocations(monsters, players);

        when(queens.getFirst().isDead()).thenReturn(true);
        play.kill(play.player(), queens.getFirst());
        verify(monsters).setEnabled(false);
        verify(players).setEnabled(true);
        play.pass(Duration.ofHours(12).minusSeconds(1));
        assertThat(queens).as("at least half a day").hasSize(1);
        play.pass(Duration.ofHours(12).plusSeconds(1));

        assertThat(queens).hasSize(2);
        verify(monsters).setEnabled(true);
        verify(players).setEnabled(false);
    }

    @Test
    void queen_shouldGoAfterThreeHours_andFavourNobody() {
        play.start();
        clearInvocations(players);

        play.pass(Duration.ofHours(3));

        assertThat(sentAway).containsExactlyElementsOf(queens);
        verify(monsters).setEnabled(false);
        verify(players, never()).setEnabled(true);
    }
}
