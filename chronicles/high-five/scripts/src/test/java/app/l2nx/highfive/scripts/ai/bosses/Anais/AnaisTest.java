/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.bosses.Anais;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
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
class AnaisTest {
    private static final int ANAIS = 25_701;
    private static final int FURNACE = 18_915;
    private static final int WARD = 18_929;
    private static final int BURNING = 1;
    private static final int BURNT_OUT = 2;
    private static final int HERO = 7;

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Spawns spawns = mock(Spawns.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Death death = mock(Death.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Neighbours neighbours = mock(Neighbours.class);
    private final List<Npc> furnaces = new ArrayList<>();
    private final List<Attackable> wards = new ArrayList<>();
    private MockedStatic<World> world;
    private ScriptPlay play;
    private Player hero;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Anais(ScriptPlay.timers(), spawns, ai, casting, death, scenes, neighbours));
        hero = play.player();
        when(hero.getObjectId()).thenReturn(HERO);
        world = mockStatic(World.class);
        world.when(() -> World.getPlayer(HERO)).thenReturn(hero);
        for (int i = 0; i < 4; i++) {
            final int handle = 100 + i;
            final Npc furnace = play.npc(FURNACE);
            when(furnace.getObjectId()).thenReturn(handle);
            world.when(() -> World.findObject(handle)).thenReturn(furnace);
            furnaces.add(furnace);
        }
        // As they happen to stand around him, not as they have come.
        when(neighbours.of(any(), anyInt(), eq(FURNACE))).thenReturn(furnaces.reversed());
        when(spawns.spawnNear(eq(WARD), any())).thenAnswer(_ -> {
            final Attackable ward = play.npc(WARD);
            Lives.begin(ward);
            wards.add(ward);
            return ward;
        });
        doAnswer(call -> {
                    final Attackable ward = call.getArgument(0);
                    when(ward.isDead()).thenReturn(true);
                    return null;
                })
                .when(death)
                .kill(any(), any());
    }

    @AfterEach
    void close() {
        play.close();
        world.close();
    }

    private Attackable anais() {
        final Attackable anais = play.npc(ANAIS);
        WorldLoopExtension.runInPass(() -> Lives.begin(anais));
        when(anais.getMaxRecoverableHp()).thenReturn(1_000);
        when(anais.getTarget()).thenReturn(hero);
        return anais;
    }

    private void strike(Attackable anais, double left) {
        when(anais.getCurrentHp()).thenReturn(left);
        play.attack(hero, anais, false);
    }

    @Test
    void furnaces_shouldBeLitInTurn_oneWithEachQuarterOfHisHealth() {
        final Attackable anais = anais();
        final double[] atMost = {1_000, 750, 500, 250};
        for (int i = 0; i < 4; i++) {
            if (i > 0) {
                strike(anais, atMost[i] + 1);
                verify(scenes, never()).changeLook(furnaces.get(i), BURNING);
            }
            strike(anais, atMost[i]);
            verify(scenes).changeLook(furnaces.get(i), BURNING);
            play.pass(Duration.ofSeconds(3));
            assertThat(wards).hasSize(i + 1);
        }
        strike(anais, 1);
        play.pass(Duration.ofSeconds(3));

        assertThat(wards).hasSize(4);
    }

    @Test
    void furnace_shouldNotBeLitTwice_whileItsWardIsOnTheWay() {
        final Attackable anais = anais();
        strike(anais, 100);
        strike(anais, 90);
        play.pass(Duration.ofMillis(2_900));
        assertThat(wards).isEmpty();
        strike(anais, 80);
        play.pass(Duration.ofMillis(100));

        assertThat(wards).hasSize(1);
        verify(scenes, times(1)).changeLook(any(), anyInt());
    }

    @Test
    void nextAnais_shouldBeginWithTheFirstFurnace() {
        final Attackable first = anais();
        strike(first, 1_000);
        play.pass(Duration.ofSeconds(3));

        strike(anais(), 1_000);

        verify(scenes, times(2)).changeLook(furnaces.getFirst(), BURNING);
        verify(scenes, never()).changeLook(furnaces.get(1), BURNING);
    }

    @Test
    void ward_shouldBlowUpBesideItsVictim_andGoAfterTwentySeconds() {
        final Attackable anais = anais();
        strike(anais, 1_000);
        play.pass(Duration.ofSeconds(3));
        final Attackable ward = wards.getFirst();
        verify(ai).attack(ward, hero);

        when(ward.calculateDistance2D(hero)).thenReturn(100.0);
        play.pass(Duration.ofSeconds(1));
        verifyNoInteractions(casting);
        when(ward.calculateDistance2D(hero)).thenReturn(99.0);
        play.pass(Duration.ofSeconds(1));
        verify(casting).cast(eq(ward), any());

        when(ward.calculateDistance2D(hero)).thenReturn(2_000.0);
        play.pass(Duration.ofMillis(17_900));
        verify(death, never()).kill(any(), any());
        play.pass(Duration.ofMillis(100));
        verify(casting, times(2)).cast(eq(ward), any());
        verify(death).kill(ward, null);
    }

    @Test
    void ward_shouldGiveUpAVictimOutOfReach_andAnswerNobodyOnceDead() {
        final Attackable anais = anais();
        strike(anais, 1_000);
        play.pass(Duration.ofSeconds(3));
        final Attackable ward = wards.getFirst();

        when(ward.calculateDistance2D(hero)).thenReturn(2_001.0);
        play.pass(Duration.ofSeconds(1));
        verify(death).kill(ward, null);
        play.pass(Duration.ofSeconds(30));

        verify(death, times(1)).kill(any(), any());
        verifyNoInteractions(casting);
    }

    @Test
    void fire_shouldBurnOutWithItsOwnWard_whoeverSlewIt() {
        final Attackable anais = anais();
        strike(anais, 500);
        play.pass(Duration.ofSeconds(3));
        strike(anais, 500);
        play.pass(Duration.ofSeconds(3));

        play.die(wards.getFirst());

        verify(scenes).changeLook(furnaces.getFirst(), BURNT_OUT);
        verify(scenes, never()).changeLook(furnaces.get(1), BURNT_OUT);
    }

    @Test
    void ward_shouldHuntNobody_whenAnaisFightsNoPlayer() {
        final Attackable anais = anais();
        when(anais.getTarget()).thenReturn(null);
        strike(anais, 1_000);
        play.pass(Duration.ofSeconds(3));
        play.pass(Duration.ofSeconds(20));

        verifyNoInteractions(ai);
        verify(death).kill(wards.getFirst(), null);
    }
}
