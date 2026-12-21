/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.guard;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;

/**
 * The source that per-address limits count: an IPv4 address itself, an IPv6 address its /64, since one host or
 * subscriber gets a whole /64 and picks any address in it.
 */
public final class SourceAddress {
    private static final int SLASH_64_BYTES = 8;

    private SourceAddress() {}

    public static InetAddress of(InetAddress address) {
        if (!(address instanceof Inet6Address)) {
            return address;
        }
        final byte[] bytes = address.getAddress();
        Arrays.fill(bytes, SLASH_64_BYTES, bytes.length, (byte) 0);
        try {
            return InetAddress.getByAddress(bytes);
        } catch (UnknownHostException e) {
            throw new IllegalStateException("16 bytes are always an IPv6 address", e);
        }
    }

    /**
     * @param address an IP literal, or the name of a peer without an IP address (a local channel), returned as it is
     */
    public static String key(String address) {
        try {
            return of(InetAddress.ofLiteral(address)).getHostAddress();
        } catch (IllegalArgumentException e) {
            return address;
        }
    }
}
