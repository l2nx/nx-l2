/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.chat.view.ChatMessage;
import app.l2nx.highfive.chat.view.LineSnooped;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Which game master listens in on whom: a snooper gets every line the snooped player gets through chat. */
@Component
@SingleWriter
public class Snooping {
    private final Map<Player, Set<Player>> snoopers = new Reference2ObjectOpenHashMap<>();

    Snooping() {}

    public void start(Player snooper, Player snooped) {
        WorldPartition.assertOwner();
        snoopers.computeIfAbsent(snooped, _ -> new ReferenceOpenHashSet<>()).add(snooper);
    }

    public void stop(Player snooper, Player snooped) {
        WorldPartition.assertOwner();
        snoopers.computeIfPresent(snooped, (_, listeners) -> {
            listeners.remove(snooper);
            return listeners.isEmpty() ? null : listeners;
        });
    }

    /** The player leaves the world: nobody listens to it any more, nor does it listen to anybody. */
    public void forget(Player player) {
        WorldPartition.assertOwner();
        snoopers.remove(player);
        stopAll(player);
    }

    void stopAll(Player snooper) {
        snoopers.values().removeIf(listeners -> listeners.remove(snooper) && listeners.isEmpty());
    }

    void forward(Player snooped, ChatMessage message) {
        final Set<Player> listeners = snoopers.get(snooped);
        if (listeners == null) {
            return;
        }

        final LineSnooped line = LineSnooped.builder()
                .snoopedHandle(snooped.getObjectId())
                .snoopedName(snooped.getName())
                .line(message)
                .build();
        // To the port, not through ChatService: two GMs snooping each other must not loop.
        for (Player snooper : listeners) {
            final ClientPort port = snooper.getPort();
            port.emit(message);
            port.emit(line);
        }
    }
}
