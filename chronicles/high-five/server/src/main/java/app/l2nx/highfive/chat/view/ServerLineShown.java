/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.TextKey;
import app.l2nx.highfive.message.view.ParamSteps;
import java.util.List;
import lombok.Builder;
import lombok.Singular;

/**
 * A line of the server in a channel of the chat, in the language of the one who reads it.
 *
 * @param speaker the name before the line, {@code null} for none
 */
@Builder(toBuilder = true)
public record ServerLineShown(
        ChatType type,
        String speaker,
        TextKey key,
        @Singular List<MessageParam> params) implements ViewEvent {
    public ServerLineShown {
        params = List.copyOf(params);
    }

    public static ServerLineShown announcement(TextKey key) {
        return announcing(key).build();
    }

    /** For an announcement whose parameters are added step by step. */
    public static ServerLineShownBuilder announcing(TextKey key) {
        return saying(ChatType.ANNOUNCEMENT, null, key);
    }

    public static ServerLineShownBuilder saying(ChatType type, String speaker, TextKey key) {
        return new ServerLineShownBuilder().type(type).speaker(speaker).key(key);
    }

    /** The line it is once it has words. */
    public ChatMessage line(String text) {
        return ChatMessage.ofServer(type, speaker, text);
    }

    public static class ServerLineShownBuilder implements ParamSteps<ServerLineShownBuilder> {}
}
