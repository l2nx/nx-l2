/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.block.BlockLists;
import app.l2nx.highfive.block.Silence;
import app.l2nx.highfive.block.SilenceSettings;
import app.l2nx.highfive.chat.view.ChatMessage;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GeneralConfig")
@ResourceLock("GameSettings.SILENCE")
class WhispersTest {
    private static final int SPEAKER = 268_435_456;
    private static final int RECEIVER = 268_435_457;

    private final ChatService chat = mock(ChatService.class);
    private final Whispers whispers = new Whispers(chat);
    private final Player speaker = player(SPEAKER, "Alice");
    private final Player receiver = player(RECEIVER, "Bob");
    private final boolean jailDisablesChat = GeneralConfig.JAIL_DISABLE_CHAT;
    private final ChangedSetting<SilenceSettings> silenceExcludes =
            ChangedSetting.of(GameSettings.SILENCE, "admits-answers=true");

    @BeforeEach
    void configure() {
        GeneralConfig.JAIL_DISABLE_CHAT = true;
    }

    @AfterEach
    void restore() {
        GeneralConfig.JAIL_DISABLE_CHAT = jailDisablesChat;
        silenceExcludes.close();
    }

    @Test
    void say_shouldReachTheReceiverAndEchoToTheSpeaker() {
        whisper(receiver);

        final ChatMessage line = ChatService.message(speaker, ChatType.WHISPER, "hi").toBuilder()
                .whisper(ChatMessage.Whisper.builder().build())
                .build();
        verify(chat).deliver(receiver, line);
        verify(chat).deliver(speaker, line.echoTo("Bob"));
    }

    static Stream<Named<Consumer<Player>>> unreachable() {
        return Stream.of(
                Named.of(
                        "refuses whispers",
                        receiver -> WorldLoopExtension.runInPass(() -> Silence.keep(receiver, true))),
                Named.of("sits in jail", receiver -> when(receiver.isJailed()).thenReturn(true)),
                Named.of(
                        "is chat banned",
                        receiver -> when(receiver.isChatBanned()).thenReturn(true)),
                Named.of(
                        "trades offline",
                        receiver -> when(receiver.getClient().isDetached()).thenReturn(true)),
                Named.of(
                        "ignores the speaker",
                        receiver ->
                                WorldLoopExtension.runInPass(() -> BlockLists.restore(receiver, List.of(SPEAKER)))));
    }

    @ParameterizedTest(name = "the receiver {0}")
    @MethodSource("unreachable")
    void say_shouldDeliverToNobody_whenTheReceiverCannotBeReached(Consumer<Player> state) {
        state.accept(receiver);

        whisper(receiver);

        verify(chat, never()).deliver(any(), any());
    }

    @Test
    void say_shouldDeliverToNobody_whenThereIsNoSuchPlayer() {
        whisper(null);

        verify(chat, never()).deliver(any(), any());
    }

    @Test
    void say_shouldLetTheReceiverAnswer_whenTheSpeakerRefusesWhispers() {
        WorldLoopExtension.runInPass(() -> Silence.keep(speaker, true));
        assertThat(isRefused()).isTrue();

        whisper(receiver);

        assertThat(isRefused()).isFalse();
    }

    private boolean isRefused() {
        return WorldLoopExtension.callInPass(() -> Silence.refuses(speaker, receiver));
    }

    private void whisper(Player found) {
        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<World> world = mockStatic(World.class);
                    MockedStatic<GmListTable> gameMasters = mockStatic(GmListTable.class)) {
                world.when(() -> World.getPlayer("Bob")).thenReturn(found);
                gameMasters.when(GmListTable::getInstance).thenReturn(mock(GmListTable.class));
                whispers.say(speaker, "Bob", "hi");
            }
        });
    }

    private static Player player(int handle, String name) {
        final Player player = mock(Player.class);
        final GameClient client = mock(GameClient.class);
        when(player.getObjectId()).thenReturn(handle);
        when(player.getName()).thenReturn(name);
        when(player.getPort()).thenReturn(mock(ClientPort.class));
        when(player.getClient()).thenReturn(client);
        return player;
    }
}
