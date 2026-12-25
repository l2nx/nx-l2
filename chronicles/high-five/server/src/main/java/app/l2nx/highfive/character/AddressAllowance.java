/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;

/** @param more players than any other address may have, 0 for as many as they like */
@Slf4j
public record AddressAllowance(String address, int more) {
    private static final Pattern WRITTEN = Pattern.compile("([^+]+)(?:\\+([1-9]\\d{0,5}))?");

    /**
     * Looks a host name up, so never on the world loop: settings are read at the start and in the background part of a
     * reload.
     *
     * @param written {@code 203.0.113.7} for no limit, {@code example.org+2} for two more
     */
    public static AddressAllowance of(String written) {
        final Matcher parts = WRITTEN.matcher(written.trim());
        if (!parts.matches()) {
            throw new IllegalArgumentException(
                    "'" + written + "' is no address, nor an address with a number as example.org+2");
        }
        final int more = parts.group(2) == null ? 0 : Integer.parseInt(parts.group(2));
        final String host = parts.group(1).trim();
        try {
            return new AddressAllowance(InetAddress.getByName(host).getHostAddress(), more);
        } catch (UnknownHostException e) {
            // No reason to keep a server down: the DNS may be out for a moment.
            log.warn("The address of {} is not known, the limit of players holds for it as for any other.", host);
            return new AddressAllowance(host, more);
        }
    }

    int limit(int most) {
        return more == 0 ? Integer.MAX_VALUE : most + more;
    }
}
