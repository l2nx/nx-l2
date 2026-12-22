/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.ChatType;
import lombok.Builder;

/**
 * @param recipientName set only on the whisper copy echoed to its sender, naming the addressee; else {@code null}
 * @param whisper {@code null} unless a player whispers to a player
 */
@Builder(toBuilder = true)
public record ChatMessage(
        int senderHandle, ChatType type, String senderName, String recipientName, String text, Whisper whisper)
        implements ViewEvent {
    /**
     * What the speaker is to the receiver.
     *
     * @param gameMaster only for one the game lists to players: a hidden game master looks like anybody else
     */
    @Builder(toBuilder = true)
    public record Whisper(int level, boolean friend, boolean sameClan, boolean sameAlliance, boolean gameMaster) {}

    /** @param speaker the shown name, {@code null} when the client shows none */
    public static ChatMessage ofServer(ChatType type, String speaker, String text) {
        return ChatMessage.builder().type(type).senderName(speaker).text(text).build();
    }

    public ChatMessage echoTo(String recipientName) {
        return toBuilder().recipientName(recipientName).build();
    }
}
