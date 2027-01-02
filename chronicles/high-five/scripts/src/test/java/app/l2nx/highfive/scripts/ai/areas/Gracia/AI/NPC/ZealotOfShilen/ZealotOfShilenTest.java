/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.NPC.ZealotOfShilen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Death;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ZealotOfShilenTest {
    private static final int ZEALOT = 18_782;
    private static final int GUARD = 32_628;
    private static final int OTHER_GUARD = 32_629;
    private static final Duration A_MOMENT = Duration.ofMillis(1);
    private static final Duration UNTIL_IT_LOOKS_AROUND = Duration.ofSeconds(10);

    // A loop per test: a guard looks around for ever.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final NpcAi ai = mock(NpcAi.class);
    private final Death death = mock(Death.class);
    private final Neighbours neighbours = mock(Neighbours.class);
    /** The nearest first. */
    private final List<Monster> inView = new ArrayList<>();

    private ScriptPlay play;

    @BeforeEach
    void setUp() {
        when(neighbours.nearest(any(), eq(Monster.class), any())).thenAnswer(call -> {
            final Predicate<Monster> fits = call.getArgument(2);
            return inView.stream().filter(fits).findFirst().orElse(null);
        });
        play = new ScriptPlay(new ZealotOfShilen(ScriptPlay.timers(), ai, death, neighbours));
    }

    @AfterEach
    void close() {
        play.close();
    }

    private Attackable guard() {
        final Attackable guard = play.npc(GUARD);
        play.spawn(guard);
        return guard;
    }

    private Monster monster() {
        final Monster monster = mock(Monster.class);
        inView.add(monster);
        return monster;
    }

    @Test
    void zealot_shouldNotWander() {
        final Attackable zealot = play.npc(ZEALOT);

        play.spawn(zealot);

        verify(ai).letWander(zealot, false);
        verifyNoMoreInteractions(ai);
        verifyNoInteractions(death);
    }

    @ParameterizedTest
    @ValueSource(ints = {GUARD, OTHER_GUARD})
    void guard_shouldBeSafeFromHarm_inEachOfItsLives(int guardId) {
        final Attackable guard = play.npc(guardId);
        play.spawn(guard);
        WorldLoopExtension.runInPass(() -> Lives.end(guard));

        play.spawn(guard);

        verify(death, times(2)).prevent(guard);
        verify(ai, times(2)).neverReturn(guard);
    }

    @Test
    void guard_shouldRunAtTheNearestLivingMonster_every10Seconds() {
        final Attackable guard = guard();
        when(monster().isDead()).thenReturn(true);
        when(monster().isDecayed()).thenReturn(true);
        final Monster near = monster();
        final Monster far = monster();

        play.pass(UNTIL_IT_LOOKS_AROUND.minus(A_MOMENT));
        verify(ai, never()).attack(any(), any());
        play.pass(A_MOMENT);
        when(near.isDead()).thenReturn(true);
        play.pass(UNTIL_IT_LOOKS_AROUND);

        final InOrder order = inOrder(ai);
        order.verify(ai).attack(guard, near);
        order.verify(ai).attack(guard, far);
    }

    @Test
    void guard_shouldStandStill_withNobodyInView() {
        guard();

        play.pass(UNTIL_IT_LOOKS_AROUND);

        verify(ai, never()).attack(any(), any());
    }

    @ParameterizedTest(name = "strikes {0}, dead {1}")
    @CsvSource({"true, false", "false, true"})
    void guard_shouldNotLookAround_whenIt(boolean strikes, boolean dead) {
        final Attackable guard = guard();
        monster();
        when(guard.isAttackingNow()).thenReturn(strikes);
        when(guard.isDead()).thenReturn(dead);

        play.pass(UNTIL_IT_LOOKS_AROUND);

        verifyNoInteractions(neighbours);
    }

    @ParameterizedTest(name = "{0} strikes: {1}")
    @CsvSource({
        "32628, false, 32628.html",
        "32629, false, 32629.html",
        "32628, true, 32628-01.html",
        "32629, true, 32628-01.html"
    })
    void guard_shouldHaveNoTimeForAPlayer_whileItStrikes(int guardId, boolean strikes, String page) {
        final Attackable guard = play.npc(guardId);
        when(guard.isAttackingNow()).thenReturn(strikes);
        final Player player = play.player();

        play.firstTalk(player, guard);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }
}
