/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.guard;

import app.l2nx.logging.RateLimitedLog;
import app.l2nx.network.channel.CloseReason;
import app.l2nx.network.channel.Connections;
import io.github.bucket4j.Bucket;
import io.netty.channel.Channel;
import io.netty.util.Attribute;
import io.netty.util.AttributeKey;
import java.time.Duration;
import lombok.extern.slf4j.Slf4j;

/**
 * Opcodes missing from the server's table, counted per connection: garbage that would otherwise keep it alive. Opcodes
 * the server knows and ignores do not count.
 */
@Slf4j
public final class UnknownOpcodes {
    private static final RateLimitedLog RATE = RateLimitedLog.everyTenSeconds();

    private static final int LIMIT = 5;
    private static final Duration WINDOW = Duration.ofMinutes(1);
    private static final AttributeKey<Bucket> KEY = AttributeKey.valueOf("l2nx.network.unknownOpcodes");

    private UnknownOpcodes() {}

    public static void report(Channel channel) {
        final Attribute<Bucket> attribute = channel.attr(KEY);
        Bucket bucket = attribute.get();
        if (bucket == null) {
            bucket = RateLimit.bucket(
                    LIMIT, LIMIT, WINDOW, new TickerTime(channel.eventLoop().ticker()));
            attribute.set(bucket);
        }
        if (!bucket.tryConsume(1)) {
            if (RATE.tryAcquire("unknown-opcodes")) {
                log.warn(
                        "Connection {} closed: more than {} unknown opcodes within {}",
                        channel.remoteAddress(),
                        LIMIT,
                        WINDOW);
            }
            Connections.close(channel, CloseReason.MALFORMED);
        }
    }
}
