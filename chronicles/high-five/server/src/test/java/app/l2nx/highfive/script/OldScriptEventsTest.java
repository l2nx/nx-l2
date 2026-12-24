/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class OldScriptEventsTest {
    private final Player player = mock(Player.class);
    private final Npc offered = mock(Npc.class);
    private final Npc clicked = mock(Npc.class);
    private final Quest script = mock(Quest.class);
    private MockedStatic<ScriptManager> managers;

    @BeforeEach
    void setUp() {
        when(clicked.getObjectId()).thenReturn(268_439_010);
        final ScriptManager manager = mock(ScriptManager.class);
        when(manager.getScript("Birthday")).thenReturn(script);
        managers = mockStatic(ScriptManager.class);
        managers.when(ScriptManager::getInstance).thenReturn(manager);
        WorldLoopExtension.runInPass(() -> World.addObject(clicked));
        near(offered);
        near(clicked);
    }

    @AfterEach
    void tearDown() {
        WorldLoopExtension.runInPass(() -> World.removeObject(clicked));
        managers.close();
    }

    private void near(Npc npc) {
        when(player.isInsideRadius2D(eq(npc), anyInt())).thenReturn(true);
    }

    @Nested
    class Send {
        @Test
        void send_shouldBeAboutTheNpcWhosePageOfferedIt_whenThePlayerTurnedToAnotherSince() {
            WorldLoopExtension.runInPass(() -> {
                Talks.turnTo(player, clicked);
                OldScriptEvents.send(player, "Birthday", "despawn_npc", offered);
            });

            verify(script).notifyEvent("despawn_npc", offered, player);
            verifyNoMoreInteractions(script);
        }

        @Test
        void send_shouldBeAboutTheLastScriptNpc_whenThePageHadNone() {
            WorldLoopExtension.runInPass(() -> {
                OldScriptEvents.turnTo(player, clicked);
                OldScriptEvents.send(player, "Birthday", "despawn_npc", null);
            });

            verify(script).notifyEvent("despawn_npc", clicked, player);
        }

        @Test
        void send_shouldBeOneRun_whenTheScriptAnswersOnAPageOfNoNpc() {
            when(script.onEventWithoutNpc("despawn_npc", player)).thenReturn(true);

            WorldLoopExtension.runInPass(() -> {
                OldScriptEvents.turnTo(player, clicked);
                OldScriptEvents.send(player, "Birthday", "despawn_npc", null);
            });

            verify(script).onEventWithoutNpc("despawn_npc", player);
            verifyNoMoreInteractions(script);
        }

        @Test
        void send_shouldDoNothing_whenTheOfferingNpcIsFarAway() {
            when(player.isInsideRadius2D(eq(offered), anyInt())).thenReturn(false);

            WorldLoopExtension.runInPass(() -> {
                OldScriptEvents.turnTo(player, clicked);
                OldScriptEvents.send(player, "Birthday", "despawn_npc", offered);
            });

            verifyNoInteractions(script);
        }
    }
}
