/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.ForgeOfTheGods;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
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
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TarBeetleTest {
    private static final int TAR_BEETLE = 18_804;
    private static final int TAR = 6_142;

    private final Casting casting = mock(Casting.class);
    private final Spawns spawns = mock(Spawns.class);
    private final List<Attackable> beetles = new ArrayList<>();
    private ScriptPlay play;
    private int allBeetles;

    @BeforeEach
    void theFirstBeetlesCome() {
        play = new ScriptPlay(new TarBeetle(
                mock(NpcAi.class), mock(Movements.class), casting, mock(Death.class), spawns, ScriptPlay.timers()));
        when(spawns.spawnOnTheGround(eq(TAR_BEETLE), any())).thenAnswer(_ -> {
            final Attackable beetle = play.npc(TAR_BEETLE);
            beetles.add(beetle);
            return beetle;
        });
        play.start();
        play.pass(Duration.ofSeconds(1));
        allBeetles = TarBeetleZones.readAll().stream()
                .mapToInt(TarBeetleZone::mostBeetles)
                .sum();
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void beetles_shouldFillTheZones_andAnotherShouldComeForOneThatIsGone() {
        assertThat(beetles).hasSize(allBeetles).isNotEmpty();

        play.pass(Duration.ofMinutes(1));
        assertThat(beetles).hasSize(allBeetles);

        WorldLoopExtension.runInPass(() -> Lives.end(beetles.getFirst()));
        play.pass(Duration.ofMinutes(1));
        assertThat(beetles).hasSize(allBeetles + 1);
    }

    @ParameterizedTest(name = "covered with tar {0}: spits tar {1}")
    @CsvSource({"0, 1", "1, 2", "2, 3"})
    void beetle_shouldSpitThickerTar(int covered, int spat) {
        final Player player = play.player();
        when(casting.levelOn(player, TAR)).thenReturn(covered);
        when(casting.canCast(any(), any())).thenReturn(true);

        play.approach(player, beetles.getFirst(), false);

        verify(casting)
                .cast(
                        eq(beetles.getFirst()),
                        eq(player),
                        argThat(tar -> tar.getSkillId() == TAR && tar.getSkillLevel() == spat));
    }

    @Test
    void beetle_shouldLeaveAPlayerAlone_whoIsCoveredWithTheThickestTar() {
        final Player player = play.player();
        when(casting.levelOn(player, TAR)).thenReturn(3);
        when(casting.canCast(any(), any())).thenReturn(true);

        play.approach(player, beetles.getFirst(), false);

        verify(casting, never()).cast(any(), any(), any());
    }

    @Test
    void beetle_shouldGo_afterItsFifthSpit() {
        spit(4);
        verify(spawns, never()).despawn(any());
        spit(1);

        verify(spawns).despawn(beetles.getFirst());
    }

    @Test
    void beetle_shouldGo_whenItHasNoManaForAnother() {
        when(beetles.getFirst().getCurrentMp()).thenReturn(56.0);
        spit(1);

        verify(spawns).despawn(beetles.getFirst());
    }

    @Test
    void onlyABeetleThatHasSpit_shouldStayLongerThanFiveMinutes() {
        spit(1);
        play.pass(Duration.ofMinutes(5));

        final Npc hasSpit = beetles.getFirst();
        verify(spawns, never()).despawn(hasSpit);
        verify(spawns).despawn(beetles.get(1));

        play.pass(Duration.ofMinutes(5));
        verify(spawns).despawn(hasSpit);
    }

    private void spit(int times) {
        final Skill tar = mock(Skill.class);
        when(tar.getId()).thenReturn(TAR);
        when(tar.getMpConsume()).thenReturn(57);
        final Attackable beetle = beetles.getFirst();
        if (beetle.getCurrentMp() == 0) {
            when(beetle.getCurrentMp()).thenReturn(1_000.0);
        }
        for (int i = 0; i < times; i++) {
            play.finishCast(beetle, tar);
        }
    }
}
