/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.guard;

import io.netty.channel.Channel;
import io.netty.util.AttributeKey;
import java.time.Duration;
import java.util.EnumSet;
import java.util.Set;

/**
 * Whether a connection is read. Several may want it paused at a time, each for a reason of its own, and it is read again once the
 * last of them is over. Meanwhile TCP holds the client back and nothing is lost. Event loop only.
 */
public final class ReadingPauses {
    private static final AttributeKey<ReadingPauses> KEY = AttributeKey.valueOf("l2nx.network.readingPauses");
    /** How long after a backlog the client may still be catching up. */
    private static final Duration CATCHING_UP = Duration.ofMinutes(1);

    private final Set<Pause> pauses = EnumSet.noneOf(Pause.class);
    private boolean serverBehind;
    private boolean wasBehind;
    /** Counts once {@link #wasBehind}. */
    private long behindUntil;

    private ReadingPauses() {}

    public enum Pause {
        /** The client has sent more than its rate. */
        RATE_LIMIT,
        /** The server has not run yet what the client has sent. */
        BACKLOG,
        /** The server goes down; this one is never over. */
        SHUTDOWN
    }

    public static void pause(Channel channel, Pause reason) {
        final ReadingPauses state = of(channel);
        if (reason == Pause.BACKLOG) {
            // A client over its rate has filled the queue itself, unless it only catches up with an earlier backlog.
            state.serverBehind = !state.pauses.contains(Pause.RATE_LIMIT) || state.excused(channel);
        }
        state.pauses.add(reason);
        channel.config().setAutoRead(false);
    }

    public static void resume(Channel channel, Pause reason) {
        final ReadingPauses state = of(channel);
        if (!state.pauses.remove(reason)) {
            return;
        }
        if ((reason == Pause.BACKLOG) && state.serverBehind) {
            state.serverBehind = false;
            state.wasBehind = true;
            state.behindUntil = now(channel) + CATCHING_UP.toNanos();
        }
        if (state.pauses.isEmpty()) {
            channel.config().setAutoRead(true);
        }
    }

    /** Whether the server is or was just behind with this client: what it has sent meanwhile comes all at once, and is no flood. */
    static boolean isExcused(Channel channel) {
        return of(channel).excused(channel);
    }

    private boolean excused(Channel channel) {
        return serverBehind || (wasBehind && ((behindUntil - now(channel)) > 0));
    }

    private static ReadingPauses of(Channel channel) {
        final ReadingPauses known = channel.attr(KEY).get();
        if (known != null) {
            return known;
        }
        final ReadingPauses state = new ReadingPauses();
        channel.attr(KEY).set(state);
        return state;
    }

    private static long now(Channel channel) {
        return channel.eventLoop().ticker().nanoTime();
    }
}
