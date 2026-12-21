/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.NpcSpoke;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class NpcSpeechTest {
    private static final int HANDLE = 0x10000001;
    private static final int SHOWN_AS = 20_120;

    private final Npc npc = mock(Npc.class, CALLS_REAL_METHODS);
    private final ClientPort near = mock(ClientPort.class);
    private final ClientPort far = mock(ClientPort.class);
    private final Player nearPlayer = player(near);
    private final Player farPlayer = player(far);

    @BeforeEach
    void placeTheNpc() {
        final NpcTemplate template = mock(NpcTemplate.class);
        when(template.getDisplayId()).thenReturn(SHOWN_AS);
        doReturn(HANDLE).when(npc).getObjectId();
        doReturn(template).when(npc).getTemplate();
        doReturn(true).when(npc).isInsideRadius3D(nearPlayer, 500);
        doReturn(false).when(npc).isInsideRadius3D(farPlayer, 500);
        doAnswer(call -> {
                    List.of(nearPlayer, farPlayer).forEach(call.<Consumer<Player>>getArgument(0));
                    return null;
                })
                .when(npc)
                .forEachViewer(any());
    }

    @Test
    void say_shouldReachEveryViewer() {
        WorldLoopExtension.runInPass(() -> npc.say(ChatType.NPC_GENERAL, NpcStringId.STAGE));

        final NpcSpoke expected = speech(ChatType.NPC_GENERAL, NpcLine.localized(NpcStringId.STAGE));
        verify(near).emit(expected);
        verify(far).emit(expected);
    }

    @Test
    void sayInRange_shouldReachTheViewersInRange() {
        final NpcLine line = new NpcLine.Text("Psst");

        WorldLoopExtension.runInPass(() -> npc.sayInRange(500, ChatType.NPC_GENERAL, line));

        verify(near).emit(speech(ChatType.NPC_GENERAL, line));
        verifyNoInteractions(far);
    }

    @Test
    void sayTo_shouldReachOnePlayer() {
        final NpcLine line = new NpcLine.Text("Only you");

        WorldLoopExtension.runInPass(() -> npc.sayTo(farPlayer, ChatType.WHISPER, line));

        verify(far).emit(speech(ChatType.WHISPER, line));
        verifyNoInteractions(near);
    }

    @Test
    void say_shouldReachEveryViewer_whenASummonSpeaks() {
        final Summon summon = mock(Summon.class, CALLS_REAL_METHODS);
        doReturn(HANDLE).when(summon).getObjectId();
        doReturn(SHOWN_AS).when(summon).getId();
        doAnswer(call -> {
                    call.<Consumer<Player>>getArgument(0).accept(nearPlayer);
                    return null;
                })
                .when(summon)
                .forEachViewer(any());

        WorldLoopExtension.runInPass(() -> summon.say(ChatType.NPC_GENERAL, NpcStringId.STAGE));

        verify(near).emit(speech(ChatType.NPC_GENERAL, NpcLine.localized(NpcStringId.STAGE)));
    }

    private static Player player(ClientPort port) {
        final Player player = mock(Player.class);
        when(player.getPort()).thenReturn(port);
        return player;
    }

    private static NpcSpoke speech(ChatType type, NpcLine line) {
        return NpcSpoke.builder()
                .npcHandle(HANDLE)
                .npcDisplayId(SHOWN_AS)
                .type(type)
                .line(line)
                .build();
    }
}
