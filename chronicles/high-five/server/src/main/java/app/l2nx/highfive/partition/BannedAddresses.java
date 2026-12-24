/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.network.channel.guard.SourceAddress;
import java.net.InetAddress;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** Kept by the world loop with the bans of addresses, asked on a network thread for every new connection. */
@Component
public class BannedAddresses {
    private final Set<String> keys = ConcurrentHashMap.newKeySet();

    /** @param key as {@link SourceAddress#key} gives it */
    public void add(String key) {
        WorldPartition.assertOwner();
        keys.add(key);
    }

    public void remove(String key) {
        WorldPartition.assertOwner();
        keys.remove(key);
    }

    /** Any thread. */
    public boolean contains(InetAddress address) {
        return keys.contains(SourceAddress.key(address.getHostAddress()));
    }
}
