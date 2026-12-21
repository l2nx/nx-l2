/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.protocol.c621;

import app.l2nx.load.bot.intent.Intent;
import io.netty.channel.Channel;

/** The game connection of one load bot; used on its event loop only. */
public interface GameLink {
    void install(Channel channel);

    void send(Intent intent);

    /** Ignored once the link is closed: closing fails a pending connect. */
    void connectFailed(Throwable cause);

    /** Idempotent. */
    void close();
}
