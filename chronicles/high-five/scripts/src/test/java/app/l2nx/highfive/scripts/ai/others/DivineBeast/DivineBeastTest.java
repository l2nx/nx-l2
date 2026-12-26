/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.DivineBeast;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.SummonPlay;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DivineBeastTest {
    private static final int DIVINE_BEAST = 14_870;
    private static final int CAT = 14_111;
    private static final int DIVINE_SUMMONER = 258;
    private static final int DIVINE_WARRIOR = 253;
    private static final Duration LOOK = Duration.ofSeconds(2);
    private static final Duration SEVERAL_LOOKS = LOOK.multipliedBy(5);

    private final Spawns spawns = mock(Spawns.class);
    private ScriptPlay play;
    private SummonPlay summons;
    private Player owner;
    private Summon beast;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new DivineBeast(ScriptPlay.timers(), spawns));
        summons = new SummonPlay(play);
        owner = play.player();
        WorldLoopExtension.runInPass(() -> Lives.begin(owner));
        beast = summons.summon(owner, DIVINE_BEAST);
        turnInto(DIVINE_SUMMONER);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @Test
    void look_shouldLeaveTheBeast_whileItsOwnerKeepsTheShape() {
        summons.appear(beast);

        play.pass(SEVERAL_LOOKS);

        verifyNoInteractions(spawns);
    }

    @Test
    void look_shouldSendTheBeastAwayOnce_whenItsOwnerHasLeftTheShape() {
        summons.appear(beast);
        play.pass(LOOK);
        leaveTheShape();

        play.pass(LOOK.minusMillis(1));
        verifyNoInteractions(spawns);
        play.pass(Duration.ofMillis(1));
        verify(spawns).dismiss(beast);

        play.pass(SEVERAL_LOOKS);
        verifyNoMoreInteractions(spawns);
    }

    @Test
    void look_shouldSendTheBeastAway_whenItsOwnerIsInAnotherShape() {
        turnInto(DIVINE_WARRIOR);
        summons.appear(beast);

        play.pass(LOOK);

        verify(spawns).dismiss(beast);
    }

    @Test
    void look_shouldLeaveAnotherServitor_andEndTheLooks() {
        summons.appear(beast);
        leaveTheShape();
        summons.summon(owner, CAT);

        play.pass(LOOK);
        verifyNoInteractions(spawns);

        summons.summon(owner, DIVINE_BEAST);
        play.pass(SEVERAL_LOOKS);
        verifyNoInteractions(spawns);
    }

    @Test
    void looks_shouldBeginAgain_withABeastCalledAfterAnotherServitor() {
        summons.appear(beast);
        summons.summon(owner, CAT);
        play.pass(LOOK);
        final Summon next = summons.summon(owner, DIVINE_BEAST);
        summons.appear(next);
        leaveTheShape();

        play.pass(LOOK);

        verify(spawns).dismiss(next);
    }

    @Test
    void appears_shouldAddNoLooks_whileTheyRun() {
        leaveTheShape();
        summons.appear(beast);
        play.pass(LOOK.dividedBy(2));
        summons.appear(beast);

        play.pass(LOOK.dividedBy(2));
        verify(spawns).dismiss(beast);

        play.pass(SEVERAL_LOOKS);
        verifyNoMoreInteractions(spawns);
    }

    @Test
    void looks_shouldEnd_whenThereIsNoSummon_andBeginWithTheNextBeast() {
        summons.appear(beast);
        when(owner.getSummon()).thenReturn(null);
        play.pass(LOOK);
        leaveTheShape();
        final Summon next = summons.summon(owner, DIVINE_BEAST);

        play.pass(SEVERAL_LOOKS);
        verifyNoInteractions(spawns);

        summons.appear(next);
        play.pass(LOOK);
        verify(spawns).dismiss(next);
    }

    @Test
    void looks_shouldEnd_whenTheOwnerHasLeft() {
        leaveTheShape();
        summons.appear(beast);
        WorldLoopExtension.runInPass(() -> Lives.end(owner));

        play.pass(SEVERAL_LOOKS);

        verifyNoInteractions(spawns);
    }

    private void turnInto(int shape) {
        final Transform transform = mock(Transform.class);
        when(transform.getId()).thenReturn(shape);
        WorldLoopExtension.runInPass(() -> Shapes.set(owner, transform));
    }

    private void leaveTheShape() {
        WorldLoopExtension.runInPass(() -> Shapes.clear(owner));
    }
}
