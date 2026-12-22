/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcFirstTalk;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class OpenTalkTest {
    private final Player player = mock(Player.class);
    private final EventDispatcher dispatcher = mock(EventDispatcher.class);

    @Test
    void openTalk_shouldAskTheFirstTalkScript_alsoAtATeleporter() {
        final Npc npc = scripted(Teleporter.class);

        openTalk(npc, 0);

        verify(dispatcher).notifyEventAsync(new OnNpcFirstTalk(npc, player), npc);
        verify(npc, never()).showChatWindow(any(), anyInt());
    }

    @Test
    void openTalk_shouldShowThePage_whenItIsNotTheFirst() {
        final Npc npc = scripted(Teleporter.class);

        openTalk(npc, 4);

        verify(npc).showChatWindow(player, 4);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(classes = {Doorman.class, DawnPriest.class, DuskPriest.class})
    void openTalk_shouldStartOver_whateverThePage(Class<? extends Npc> type) {
        final Npc npc = scripted(type);

        openTalk(npc, 4);

        verify(npc).showChatWindow(player);
    }

    private static <T extends Npc> T scripted(Class<T> type) {
        final T npc = mock(type, CALLS_REAL_METHODS);
        doReturn(true).when(npc).hasListener(EventType.ON_NPC_FIRST_TALK);
        doNothing().when(npc).showChatWindow(any());
        doNothing().when(npc).showChatWindow(any(), anyInt());
        return npc;
    }

    private void openTalk(Npc npc, int page) {
        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<EventDispatcher> dispatchers = mockStatic(EventDispatcher.class)) {
                dispatchers.when(EventDispatcher::getInstance).thenReturn(dispatcher);
                npc.openTalk(player, page);
            }
        });
    }
}
