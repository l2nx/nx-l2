/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.login.session;

import app.l2nx.login.config.LoginProperties;
import app.l2nx.login.gameserver.model.Subnet;
import app.l2nx.network.channel.guard.SourceAddress;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Expiry;
import com.github.benmanes.caffeine.cache.Ticker;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class AddressBans {
    private static final long PERMANENT = Long.MAX_VALUE;

    private final LoginProperties properties;
    private final List<Subnet> listed;

    /** The clock of the bans and the failed-login counter; a test replaces it before the first ban or failure. */
    Ticker ticker = Ticker.systemTicker();

    /** The end of each ban in {@link #ticker} nanoseconds by {@link #banKey} form, {@link #PERMANENT} for none. */
    private final Cache<String, Long> bans = Caffeine.newBuilder()
            .expireAfter(Expiry.writing(this::remaining))
            .ticker(() -> ticker.read())
            .build();

    /**
     * Failures by {@link SourceAddress#key source}, lapsing after {@code failed-logins-window}. A successful login must
     * not clear it: an attacker could reset it by logging in to a throwaway account in between.
     */
    private final Cache<String, Integer> failedLogins = Caffeine.newBuilder()
            // A host holds many IPv6 /64 sources; the bound keeps their counters from growing without end.
            .maximumSize(100_000)
            .expireAfter(Expiry.writing(this::failedLoginsWindow))
            .ticker(() -> ticker.read())
            .build();

    /** @throws IllegalArgumentException when a listed address is no IP literal or has an invalid prefix length */
    public AddressBans(LoginProperties properties) {
        this.properties = properties;
        listed = properties.ban().addresses().stream().map(AddressBans::listed).toList();
    }

    private static Subnet listed(String address) {
        try {
            // A plain IPv6 address bans its /64, as every other address ban does.
            final boolean plainIpv6 =
                    (address.indexOf('/') < 0) && (InetAddress.ofLiteral(address) instanceof Inet6Address);
            return new Subnet(plainIpv6 ? address + "/64" : address);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "l2nx.login.ban.addresses holds '" + address + "', which is no IP literal or CIDR prefix", e);
        }
    }

    /**
     * Keeps the later of the old and new end, so a shorter ban never cuts a longer one.
     *
     * @param address an IP literal; a host name is refused, not resolved
     * @param durationMillis zero or less bans permanently
     * @return {@code false} when the address is not an IP literal; the caller logs it, it knows where it came from
     */
    public boolean add(String address, long durationMillis) {
        final String key = banKey(address);
        if (key == null) {
            return false;
        }
        final long now = ticker.read();
        final long end = now + TimeUnit.MILLISECONDS.toNanos(durationMillis);
        // An end that overflows lies past any ticker reading, so it is permanent as well.
        bans.asMap().merge(key, ((durationMillis <= 0) || (end < now)) ? PERMANENT : end, Math::max);
        return true;
    }

    /** The {@link SourceAddress} form that {@link #isBanned} looks up: an IPv6 ban covers its /64. */
    private static String banKey(String address) {
        if (address == null) {
            return null;
        }
        try {
            return SourceAddress.of(InetAddress.ofLiteral(address)).getHostAddress();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public boolean isBanned(InetAddress address) {
        if (bans.getIfPresent(SourceAddress.of(address).getHostAddress()) != null) {
            return true;
        }
        final byte[] bytes = address.getAddress();
        for (Subnet subnet : listed) {
            if (subnet.isInSubnet(bytes)) {
                return true;
            }
        }
        return false;
    }

    public void loginFailed(String address) {
        final String source = SourceAddress.key(address);
        if (failedLogins.asMap().merge(source, 1, Integer::sum)
                < properties.ban().failedLogins()) {
            return;
        }
        // Fresh attempts once the ban ends; an address that cannot be banned warns again only after as many failures.
        failedLogins.invalidate(source);
        if (add(source, properties.ban().duration().toMillis())) {
            log.warn("Added banned address {}! Too many login attempts.", source);
        } else {
            log.warn("Could not ban address {} after too many login attempts: it is not an IP address.", source);
        }
    }

    private Duration remaining(String address, long end) {
        return Duration.ofNanos(end == PERMANENT ? PERMANENT : end - ticker.read());
    }

    /** Read per write rather than at construction, where the field initializers run before the properties are set. */
    private Duration failedLoginsWindow(String address, Integer failures) {
        return properties.ban().failedLoginsWindow();
    }
}
