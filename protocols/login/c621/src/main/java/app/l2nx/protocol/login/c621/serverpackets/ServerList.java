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
package app.l2nx.protocol.login.c621.serverpackets;

import app.l2nx.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import lombok.Builder;

@Builder(toBuilder = true)
public record ServerList(List<Server> servers, int lastServer, List<Characters> characters)
        implements LoginServerPacket {
    private static final int IP_SIZE = 4;
    private static final int COUNTED_MARKER = 0x00;
    private static final int PER_SERVER_MARKER = 0xA4;

    public ServerList {
        servers = List.copyOf(Objects.requireNonNull(servers, "servers"));
        characters = List.copyOf(Objects.requireNonNull(characters, "characters"));
    }

    /**
     * The layout of the character counts after the servers. Server families write different ones and the packet does
     * not tell them apart, so the reader is told which one to expect. With a single server {@link #PER_SERVER_PAIRS}
     * and {@link #PER_SERVER_TRIPLETS} look alike, so the caller must know the layout.
     */
    public enum CharacterCountsLayout {
        /**
         * Marker 0, a counter, then per entry: server id, character count, the number of characters pending deletion
         * and the seconds left for each. Mobius High Five and Interlude, L2J Server and this packet's {@link #write}.
         */
        COUNTED,
        /**
         * Marker 0xA4, no counter, one entry per listed server in list order: server id, character count, the number
         * of characters pending deletion and the seconds left for each. L2J High Five forks of the Eternity line.
         */
        PER_SERVER_TRIPLETS,
        /**
         * Marker 0xA4, no counter, one entry per listed server in list order: server id and character count. Mobius
         * Classic and Essence. Without character data the server writes the marker alone, which reads as an empty
         * list.
         */
        PER_SERVER_PAIRS
    }

    /**
     * @param ip the IPv4 address in network order
     * @param serverType flags: 1 normal, 2 relax, 4 public test, 8 no label, 16 character creation restricted, 32
     *     event, 64 free
     */
    @Builder(toBuilder = true)
    public record Server(
            int id,
            byte[] ip,
            int port,
            int ageLimit,
            boolean pvp,
            int currentPlayers,
            int maxPlayers,
            boolean up,
            int serverType,
            boolean brackets) {
        public Server {
            Objects.requireNonNull(ip, "ip");
            if (ip.length != IP_SIZE) {
                throw new IllegalArgumentException("An IPv4 address has " + IP_SIZE + " bytes, not " + ip.length);
            }
            ip = ip.clone();
        }

        @Override
        public byte[] ip() {
            return ip.clone();
        }

        @Override
        public boolean equals(Object other) {
            return (other instanceof Server that)
                    && (id == that.id)
                    && Arrays.equals(ip, that.ip)
                    && (port == that.port)
                    && (ageLimit == that.ageLimit)
                    && (pvp == that.pvp)
                    && (currentPlayers == that.currentPlayers)
                    && (maxPlayers == that.maxPlayers)
                    && (up == that.up)
                    && (serverType == that.serverType)
                    && (brackets == that.brackets);
        }

        @Override
        public int hashCode() {
            return (31 * Objects.hash(id, port, ageLimit, pvp, currentPlayers, maxPlayers, up, serverType, brackets))
                    + Arrays.hashCode(ip);
        }

        @Override
        public String toString() {
            return "Server[id=" + id + ", ip=" + (ip[0] & 0xFF) + "." + (ip[1] & 0xFF) + "." + (ip[2] & 0xFF) + "."
                    + (ip[3] & 0xFF) + ", port=" + port + ", ageLimit=" + ageLimit + ", pvp=" + pvp
                    + ", currentPlayers=" + currentPlayers + ", maxPlayers=" + maxPlayers + ", up=" + up
                    + ", serverType=" + serverType + ", brackets=" + brackets + "]";
        }
    }

    /**
     * @param pendingDeletion seconds left until deletion, one per character pending deletion
     */
    @Builder(toBuilder = true)
    public record Characters(int serverId, int count, int[] pendingDeletion) {
        public Characters {
            pendingDeletion =
                    Objects.requireNonNull(pendingDeletion, "pendingDeletion").clone();
        }

        @Override
        public int[] pendingDeletion() {
            return pendingDeletion.clone();
        }

        @Override
        public boolean equals(Object other) {
            return (other instanceof Characters that)
                    && (serverId == that.serverId)
                    && (count == that.count)
                    && Arrays.equals(pendingDeletion, that.pendingDeletion);
        }

        @Override
        public int hashCode() {
            return (31 * ((31 * Integer.hashCode(serverId)) + Integer.hashCode(count)))
                    + Arrays.hashCode(pendingDeletion);
        }

        @Override
        public String toString() {
            return "Characters[serverId=" + serverId + ", count=" + count + ", pendingDeletion="
                    + Arrays.toString(pendingDeletion) + "]";
        }
    }

    /**
     * @param body the packet after its opcode
     */
    public static ServerList read(ByteBuf body, CharacterCountsLayout layout) {
        try {
            final int serverCount = body.readUnsignedByte();
            final int lastServer = body.readUnsignedByte();
            final List<Server> servers = new ArrayList<>(serverCount);
            for (int i = 0; i < serverCount; i++) {
                servers.add(readServer(body));
            }
            return ServerList.builder()
                    .servers(servers)
                    .lastServer(lastServer)
                    .characters(readCharacters(body, servers, layout))
                    .build();
        } catch (IndexOutOfBoundsException e) {
            throw new PacketDecodeException("ServerList read past the end of its frame", e);
        }
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(LoginServerOpcode.SERVER_LIST.opcode());
        out.writeByte(servers.size());
        out.writeByte(lastServer);
        for (Server server : servers) {
            out.writeByte(server.id());
            out.writeBytes(server.ip);
            out.writeIntLE(server.port());
            out.writeByte(server.ageLimit());
            out.writeByte(server.pvp() ? 1 : 0);
            out.writeShortLE(server.currentPlayers());
            out.writeShortLE(server.maxPlayers());
            out.writeByte(server.up() ? 1 : 0);
            out.writeIntLE(server.serverType());
            out.writeByte(server.brackets() ? 1 : 0);
        }
        out.writeShortLE(0);
        out.writeByte(characters.size());
        for (Characters entry : characters) {
            out.writeByte(entry.serverId());
            out.writeByte(entry.count());
            out.writeByte(entry.pendingDeletion.length);
            for (int seconds : entry.pendingDeletion) {
                out.writeIntLE(seconds);
            }
        }
    }

    private static List<Characters> readCharacters(ByteBuf body, List<Server> servers, CharacterCountsLayout layout) {
        final int marker = body.readUnsignedShortLE();
        final int expectedMarker = layout == CharacterCountsLayout.COUNTED ? COUNTED_MARKER : PER_SERVER_MARKER;
        if (marker != expectedMarker) {
            throw new PacketDecodeException("ServerList character counts in layout " + layout + " start with 0x"
                    + Integer.toHexString(expectedMarker) + ", not 0x" + Integer.toHexString(marker));
        }
        if (layout == CharacterCountsLayout.COUNTED) {
            return readEntries(body, body.readUnsignedByte(), true);
        }
        // Mobius writes the pairs only when the server has character data; server ids start at 1, so a zero is padding.
        if (layout == CharacterCountsLayout.PER_SERVER_PAIRS
                && body.isReadable()
                && body.getUnsignedByte(body.readerIndex()) == 0) {
            return List.of();
        }
        final List<Characters> entries =
                readEntries(body, servers.size(), layout == CharacterCountsLayout.PER_SERVER_TRIPLETS);
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).serverId() != servers.get(i).id()) {
                throw new PacketDecodeException("ServerList character counts in layout " + layout + " name server "
                        + entries.get(i).serverId() + " where the list has server "
                        + servers.get(i).id());
            }
        }
        return entries;
    }

    private static List<Characters> readEntries(ByteBuf body, int count, boolean withDeletions) {
        final List<Characters> entries = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            final int serverId = body.readUnsignedByte();
            final int characters = body.readUnsignedByte();
            final int[] pendingDeletion = new int[withDeletions ? body.readUnsignedByte() : 0];
            for (int j = 0; j < pendingDeletion.length; j++) {
                pendingDeletion[j] = body.readIntLE();
            }
            entries.add(Characters.builder()
                    .serverId(serverId)
                    .count(characters)
                    .pendingDeletion(pendingDeletion)
                    .build());
        }
        return entries;
    }

    private static Server readServer(ByteBuf body) {
        final int id = body.readUnsignedByte();
        final byte[] ip = new byte[IP_SIZE];
        body.readBytes(ip);
        return Server.builder()
                .id(id)
                .ip(ip)
                .port(body.readIntLE())
                .ageLimit(body.readUnsignedByte())
                .pvp(body.readByte() != 0)
                .currentPlayers(body.readUnsignedShortLE())
                .maxPlayers(body.readUnsignedShortLE())
                .up(body.readByte() != 0)
                .serverType(body.readIntLE())
                .brackets(body.readByte() != 0)
                .build();
    }
}
