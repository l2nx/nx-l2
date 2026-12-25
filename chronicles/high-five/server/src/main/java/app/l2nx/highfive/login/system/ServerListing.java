/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.login.system;

import app.l2nx.highfive.config.ListingSettings;
import app.l2nx.highfive.config.ServerType;
import app.l2nx.highfive.login.ListingAttribute;
import app.l2nx.highfive.login.ListingStatus;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.stereotype.Component;

/**
 * This server's entry in the login server's list. What a game master sets by command lives here and holds
 * until the next start; a reload changes the rest.
 */
@Component
@RequiredArgsConstructor
public class ServerListing {
    @Getter
    @Setter
    private volatile String serverName;

    // The settings until a game master sets these.
    private volatile Integer maxPlayers;
    private volatile Integer type;
    private volatile Integer age;
    private volatile ListingStatus status;

    private volatile boolean closed;

    private final Supplier<ListingSettings> settings;

    public Map<ListingAttribute, Integer> full() {
        final Map<ListingAttribute, Integer> attributes = new EnumMap<>(ListingAttribute.class);
        attributes.put(ListingAttribute.SQUARE_BRACKET, settings.get().brackets() ? 1 : 0);
        attributes.put(ListingAttribute.TYPE, getType());
        // The runtime status: a registration during shutdown must not open the server again.
        attributes.put(ListingAttribute.STATUS, getStatus().code());
        attributes.put(ListingAttribute.AGE, ageCode(getAge()));
        attributes.put(ListingAttribute.MAX_PLAYERS, getMaxPlayers());
        return attributes;
    }

    public ListingStatus getStatus() {
        if (closed) {
            return ListingStatus.DOWN;
        }
        final ListingStatus set = status;
        if (set != null) {
            return set;
        }
        return settings.get().gmOnly() ? ListingStatus.GM_ONLY : ListingStatus.AUTO;
    }

    public void setStatus(ListingStatus status) {
        this.status = status;
        closed = false;
    }

    /** Shows the server as down until {@link #reopen} or the next {@link #setStatus}. */
    public void close() {
        closed = true;
    }

    /** Shows the status from before {@link #close} again. */
    public void reopen() {
        closed = false;
    }

    public int getMaxPlayers() {
        final Integer set = maxPlayers;
        return set != null ? set : settings.get().maxPlayers();
    }

    public void setMaxPlayers(int maxPlayers) {
        this.maxPlayers = maxPlayers;
    }

    /** @return the bits of {@link ServerType} */
    public int getType() {
        final Integer set = type;
        return set != null ? set : ServerType.bits(settings.get().types());
    }

    public void setType(int type) {
        this.type = type;
    }

    public int getAge() {
        final Integer set = age;
        return set != null ? set : settings.get().age();
    }

    public void setAge(int age) {
        this.age = age;
    }

    /** The list knows the age limits 15 and 18; any other value shows as none. */
    public static int ageCode(int age) {
        return switch (age) {
            case 15, 18 -> age;
            default -> 0;
        };
    }
}
