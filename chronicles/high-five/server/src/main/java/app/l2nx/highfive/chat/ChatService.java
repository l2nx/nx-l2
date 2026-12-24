/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat;

import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.highfive.chat.view.ChatMessage;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.friend.FriendLists;
import app.l2nx.highfive.replication.Replication;
import java.util.Collection;
import org.springframework.stereotype.Component;

/**
 * Delivers player chat. A snooped receiver forwards what it receives to its snoopers.
 */
@Component
public class ChatService {
    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static ChatService instance;

    private final Snooping snooping;

    ChatService(Snooping snooping) {
        this.snooping = snooping;
        instance = this;
    }

    // TODO (#41): callers receive the bean through their constructor.
    public static ChatService getInstance() {
        final ChatService bound = instance;
        if (bound == null) {
            throw new IllegalStateException("ChatService is not bound: the Spring context has not created it");
        }
        return bound;
    }

    public static ChatMessage message(Player sender, ChatType type, String text) {
        return message(sender, sender.getName(), type, text);
    }

    public static ChatMessage whisper(Player sender, Player receiver, String text) {
        return message(sender, ChatType.WHISPER, text).toBuilder()
                .whisper(ChatMessage.Whisper.builder()
                        .level(sender.getLevel())
                        .friend(FriendLists.isFriend(receiver, sender.getObjectId()))
                        .sameClan((sender.getClanId() > 0) && (sender.getClanId() == receiver.getClanId()))
                        .sameAlliance((sender.getAllyId() > 0) && (sender.getAllyId() == receiver.getAllyId()))
                        .gameMaster(GmListTable.getInstance().isListed(sender))
                        .build())
                .build();
    }

    /** @param senderName the name receivers see when it is not the sender's own: general chat shows the visible one */
    public static ChatMessage message(Player sender, String senderName, ChatType type, String text) {
        return ChatMessage.builder()
                .senderHandle(sender.getObjectId())
                .type(type)
                .senderName(senderName)
                .text(text)
                .build();
    }

    /**
     * A line of the server in a chat channel; it is nobody's talk, so it is not snooped.
     *
     * @param speaker the name shown before the line, {@code null} for none
     */
    public static void notice(Iterable<Player> receivers, ChatType type, String speaker, String text) {
        Replication.tell(receivers, ChatMessage.ofServer(type, speaker, text));
    }

    public static void notice(Player receiver, ChatType type, String speaker, String text) {
        receiver.getPort().emit(ChatMessage.ofServer(type, speaker, text));
    }

    public void snoop(Player snooper, Player snooped) {
        snooping.start(snooper, snooped);
    }

    /** The player listens to nobody any more. */
    public void stopSnooping(Player snooper) {
        snooping.stopAll(snooper);
    }

    public void forget(Player player) {
        snooping.forget(player);
    }

    public void deliver(Player receiver, ChatMessage message) {
        receiver.getPort().emit(message);
        snooping.forward(receiver, message);
    }

    public void deliverAll(Collection<Player> receivers, ChatMessage message) {
        Audience.emit(message, send -> {
            for (Player receiver : receivers) {
                send.accept(receiver.getPort());
                snooping.forward(receiver, message);
            }
        });
    }
}
