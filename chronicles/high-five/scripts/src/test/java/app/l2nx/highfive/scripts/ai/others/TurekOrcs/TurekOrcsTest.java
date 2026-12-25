/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.TurekOrcs;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptEvent;
import app.l2nx.highfive.script.ScriptEvents;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TurekOrcsTest {
    private static final int ORC = 20_495;
    private static final int REFUGE = 5_000;
    private static final int ENOUGH_BLOWS = 200;

    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final ScriptEvents events = mock(ScriptEvents.class);
    private final Speech speech = mock(Speech.class);

    @Test
    void orc_shouldRunForHelpOnce_andGoHomeWhenItHasRecovered() {
        try (ScriptPlay play = play()) {
            final Player enemy = play.player();
            when(enemy.getMaxHp()).thenReturn(1_000);
            when(enemy.getCurrentHp()).thenReturn(1_000.0);
            final Attackable orc = orc(play);

            for (int blow = 0; blow < ENOUGH_BLOWS; blow++) {
                play.attack(enemy, orc, false);
            }
            verify(ai, times(1)).pause(orc);
            verify(speech, times(1)).sayInGeneralChat(eq(orc), any());
            verify(movements, times(1)).runTo(eq(orc), argThat(place -> place.getX() == REFUGE));

            play.finishMove(orc);
            verify(movements, times(2)).runTo(eq(orc), any());
            verify(events, never()).send(any(), anyInt(), any());

            when(orc.getX()).thenReturn(REFUGE);
            when(orc.getY()).thenReturn(REFUGE);
            play.finishMove(orc);
            verify(ai, times(1)).resume(orc);
            verify(events, times(1)).send(eq(orc), eq(400), any());

            when(orc.getCurrentHp()).thenReturn(701.0);
            play.pass(Duration.ofSeconds(15));
            verify(movements).goHome(orc);

            when(movements.isAtHome(orc)).thenReturn(true);
            play.finishMove(orc);
            verify(ai, times(2)).resume(orc);
        }
    }

    @Test
    void orc_shouldStay_beforeAnEnemyWhoIsAboutToFall() {
        try (ScriptPlay play = play()) {
            final Player enemy = play.player();
            when(enemy.getMaxHp()).thenReturn(1_000);
            when(enemy.getCurrentHp()).thenReturn(250.0);
            final Attackable orc = orc(play);

            for (int blow = 0; blow < ENOUGH_BLOWS; blow++) {
                play.attack(enemy, orc, false);
            }

            verify(movements, never()).runTo(any(), any());
        }
    }

    @Test
    void orc_shouldRunOn_whenAnotherOneCallsForHelp() {
        try (ScriptPlay play = play()) {
            final Player enemy = play.player();
            when(enemy.getMaxHp()).thenReturn(1_000);
            when(enemy.getCurrentHp()).thenReturn(1_000.0);
            final Attackable caller = orc(play);
            final Attackable running = orc(play);
            for (int blow = 0; blow < ENOUGH_BLOWS; blow++) {
                play.attack(enemy, caller, false);
                play.attack(enemy, running, false);
            }
            verify(ai).pause(running);
            when(caller.getX()).thenReturn(REFUGE);
            when(caller.getY()).thenReturn(REFUGE);
            play.finishMove(caller);
            final ArgumentCaptor<ScriptEvent> warning = ArgumentCaptor.forClass(ScriptEvent.class);
            verify(events).send(eq(caller), anyInt(), warning.capture());

            final Attackable calm = orc(play);
            try (MockedStatic<World> world = mockStatic(World.class)) {
                world.when(() -> World.getPlayer(anyInt())).thenReturn(enemy);
                play.hear(calm, caller, warning.getValue());
                play.hear(running, caller, warning.getValue());
            }

            verify(ai).attack(eq(calm), eq(enemy), anyInt());
            verify(ai, never()).attack(eq(running), any(), anyInt());
        }
    }

    private static Attackable orc(ScriptPlay play) {
        final Attackable orc = play.npc(ORC);
        when(orc.getMaxHp()).thenReturn(1_000);
        when(orc.getCurrentHp()).thenReturn(400.0);
        when(orc.hasAIValue(anyString())).thenReturn(true);
        when(orc.getAIValue(anyString())).thenReturn(REFUGE);
        return orc;
    }

    private ScriptPlay play() {
        return new ScriptPlay(new TurekOrcs(movements, ai, events, speech, ScriptPlay.timers()));
    }
}
