/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat;

import app.l2nx.highfive.chat.view.ChatMessage;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Says a line on a channel. Every channel of the server goes this way. */
@Slf4j
@Component
public class ChatChannels {
    private final Map<ChatType, ChatChannel> channels;
    private final ChatService chat;

    /** Fails the start when two channels claim one type. */
    ChatChannels(List<ChatChannel> channels, ChatService chat) {
        this.channels = channels.stream().collect(Collectors.toMap(ChatChannel::type, Function.identity()));
        this.chat = chat;
    }

    public void say(Player speaker, ChatType type, String text) {
        final ChatChannel channel = channels.get(type);
        if (channel == null) {
            log.info("{} spoke on {}, which is no channel of the server", speaker, type);
            return;
        }

        final ChatRefusal refusal = channel.refusal().apply(speaker);
        if (refusal != null) {
            refusal.tell(speaker);
            return;
        }

        final ChatMessage message = message(speaker, type, text);
        if (channel.archive() != null) {
            channel.archive().accept(speaker, message);
        }

        deliver(speaker, channel, message);
    }

    private void deliver(Player speaker, ChatChannel channel, ChatMessage message) {
        final Collection<Player> audience = channel.audience().apply(speaker);
        final List<Player> receivers = new ArrayList<>(audience.size());
        final List<Player> opposing = new ArrayList<>();
        for (Player player : audience) {
            if (player == speaker) {
                receivers.add(player);
            } else if (channel.heardByWhoIgnores() || !BlockList.isBlocked(player, speaker)) {
                switch (channel.factions()) {
                    case ANY -> receivers.add(player);
                    case OWN -> {
                        if (ChatRules.sameFactionOrNone(speaker, player)) {
                            receivers.add(player);
                        }
                    }
                    case SCRAMBLED -> (ChatRules.opposingFactions(speaker, player) ? opposing : receivers).add(player);
                }
            }
        }

        chat.deliverAll(receivers, message);
        if (!opposing.isEmpty()) {
            chat.deliverAll(
                    opposing,
                    message.toBuilder().text(ScrambledText.of(message.text())).build());
        }
    }

    private static ChatMessage message(Player speaker, ChatType type, String text) {
        final String name = (type == ChatType.GENERAL) ? speaker.getAppearance().getVisibleName() : speaker.getName();
        return ChatService.message(speaker, name, type, text);
    }
}
