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
package app.l2nx.login.gameserver.model;

import app.l2nx.login.gslink.GameServerLink;
import app.l2nx.login.network.LoginClient;
import app.l2nx.login.protocol.LoginVariant;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import org.apache.commons.lang3.StringUtils;

public class GameServerInfo {
    @Getter
    @Setter
    private int id;

    @Getter
    private final byte[] hexId;

    @Getter
    @Setter
    private volatile boolean authed;

    @Getter
    @Setter
    private volatile GameServerLink gameServerLink;

    /** The chronicle the game server last registered with, {@code null} if it never registered. */
    @Getter
    @Setter
    private volatile String chronicle;

    // Listing fields: the GS-link's gRPC thread publishes them, the login lanes read them without the monitor.
    @Getter
    @Setter
    private volatile ListingStatus status;

    // Replaced whole, never changed in place: a server list reads it while the server registers again.
    private volatile List<GameServerAddress> addresses = List.of();

    @Getter
    @Setter
    private volatile int port;

    private static final boolean IS_PVP = true;

    @Getter
    @Setter
    private volatile int serverType;

    @Getter
    @Setter
    private volatile int ageLimit;

    @Getter
    @Setter
    private volatile boolean showingBrackets;

    @Getter
    @Setter
    private volatile int maxPlayers;

    public GameServerInfo(int id, byte[] hexId) {
        this.id = id;
        this.hexId = hexId;
        status = ListingStatus.DOWN;
    }

    public int getCurrentPlayerCount() {
        final GameServerLink link = gameServerLink;
        return (link != null) ? link.getPlayerCount() : 0;
    }

    public boolean isOpenTo(LoginVariant variant) {
        final String current = chronicle;
        return (current != null) && variant.chronicles().contains(current);
    }

    public boolean canLogin(LoginClient client) {
        final ListingStatus current = status;
        if (current == ListingStatus.DOWN) {
            return false;
        }

        if ((current == ListingStatus.GM_ONLY) || (getCurrentPlayerCount() >= getMaxPlayers())) {
            return client.getAccessLevel() > 0;
        }

        return client.getAccessLevel() >= 0;
    }

    public boolean isPvp() {
        return IS_PVP;
    }

    public void setDown() {
        setAuthed(false);
        setPort(0);
        setGameServerLink(null);
        status = ListingStatus.DOWN;
    }

    public void setServerAddresses(List<GameServerAddress> addresses) {
        this.addresses = List.copyOf(addresses);
    }

    /** @return the IPv4 address of the first pair whose subnet holds {@code client}, {@code null} if none does */
    public byte[] getServerAddress(byte[] client) {
        for (GameServerAddress address : addresses) {
            if (address.isInSubnet(client)) {
                return address.getIpv4();
            }
        }

        return null;
    }

    public List<String> getServerAddresses() {
        return addresses.stream().map(GameServerAddress::toString).toList();
    }

    public static final class GameServerAddress extends Subnet {
        private final String host;
        private final byte[] ipv4;

        private GameServerAddress(String subnet, String host, byte[] ipv4) throws UnknownHostException {
            super(subnet);
            this.host = host;
            this.ipv4 = ipv4;
        }

        /**
         * The first IPv4 address of {@code host}: the server list has room for IPv4 only.
         * @throws UnknownHostException when either is blank, the host has no IPv4 address, or the subnet is no address
         * @throws IllegalArgumentException when the subnet's prefix length is invalid
         */
        public static GameServerAddress resolve(String subnet, String host) throws UnknownHostException {
            // A blank name resolves to the loopback address.
            if (StringUtils.isBlank(host) || StringUtils.isBlank(subnet)) {
                throw new UnknownHostException("the host and the subnet must not be blank");
            }
            for (InetAddress address : InetAddress.getAllByName(host)) {
                if (address instanceof Inet4Address) {
                    return new GameServerAddress(subnet, host, address.getAddress());
                }
            }
            throw new UnknownHostException(host + " has no IPv4 address");
        }

        public byte[] getIpv4() {
            return ipv4.clone();
        }

        @Override
        public String toString() {
            return host + "/" + super.toString();
        }
    }
}
