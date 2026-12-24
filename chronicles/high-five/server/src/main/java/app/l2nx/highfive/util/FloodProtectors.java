/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.util;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClient;
import io.github.bucket4j.Bucket;
import java.util.EnumMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * What one client may do how often. Whoever goes over a limit is refused that action and nothing else happens to it; who
 * floods the server with packets is disconnected by the network.
 */
@RequiredArgsConstructor
public class FloodProtectors {
    private final GameClient client;
    // Made on the world loop when first asked for: the client is made on a network thread, which has no game time.
    private final Map<PacketLimit, Bucket> limits = new EnumMap<>(PacketLimit.class);

    public boolean admits(PacketLimit kind) {
        if (kind.isOfTheSettings() && isGameMaster()) {
            return true;
        }
        return takes(kind) && (!kind.isShown() || takes(PacketLimit.SHOWN));
    }

    private boolean takes(PacketLimit kind) {
        final Bucket bucket = limits.computeIfAbsent(kind, PacketLimit::newBucket);
        return (bucket == null) || bucket.tryConsume(1);
    }

    private boolean isGameMaster() {
        final Player player = client.getPlayer();
        return (player != null) && player.isGM();
    }
}
