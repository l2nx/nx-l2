/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.view.ChatMessage;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.friend.FriendLists;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class WhisperTest {
    private final Player speaker = player(1, "Alice");
    private final Player receiver = player(2, "Bob");

    @Test
    void whisper_shouldTellWhatTheSpeakerIsToTheReceiver() {
        when(speaker.getLevel()).thenReturn(40);
        WorldLoopExtension.runInPass(() -> FriendLists.restore(receiver, List.of(1)));
        when(speaker.getClanId()).thenReturn(7);
        when(receiver.getClanId()).thenReturn(7);

        assertThat(whisper())
                .isEqualTo(ChatMessage.Whisper.builder()
                        .level(40)
                        .friend(true)
                        .sameClan(true)
                        .build());
    }

    @Test
    void whisper_shouldNotTellAHiddenGameMaster_inNoCopyOfTheLine() {
        when(speaker.isGM()).thenReturn(true);

        assertThat(WorldLoopExtension.<Boolean>callInPass(() -> {
                    GmListTable.getInstance().addGm(speaker, true);
                    try {
                        final ChatMessage line = ChatService.whisper(speaker, receiver, "hi");
                        return line.whisper().gameMaster()
                                || line.echoTo("Bob").whisper().gameMaster();
                    } finally {
                        GmListTable.getInstance().deleteGm(speaker);
                    }
                }))
                .isFalse();
    }

    @Test
    void whisper_shouldTellAGameMaster_whenTheGameListsThem_untilTheirRightsAreTaken() {
        when(speaker.isGM()).thenReturn(true);
        assertThat(isListedShownAsGameMaster()).isTrue();

        when(speaker.isGM()).thenReturn(false);
        assertThat(isListedShownAsGameMaster()).isFalse();
    }

    private boolean isListedShownAsGameMaster() {
        return WorldLoopExtension.<Boolean>callInPass(() -> {
            GmListTable.getInstance().addGm(speaker, false);
            try {
                return ChatService.whisper(speaker, receiver, "hi").whisper().gameMaster();
            } finally {
                GmListTable.getInstance().deleteGm(speaker);
            }
        });
    }

    private ChatMessage.Whisper whisper() {
        return WorldLoopExtension.callInPass(
                () -> ChatService.whisper(speaker, receiver, "hi").whisper());
    }

    private static Player player(int handle, String name) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(handle);
        when(player.getName()).thenReturn(name);
        return player;
    }
}
