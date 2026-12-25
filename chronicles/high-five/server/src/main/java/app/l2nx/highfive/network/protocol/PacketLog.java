/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;

/**
 * The packets by their names, each kind under a logger of its own: {@code logging.level.packets.server=debug} writes what
 * we send, {@code logging.level.packets.server.UserInfo=off} leaves one out.
 */
public final class PacketLog {
    private static final Logger CLIENT_LOG = LoggerFactory.getLogger("packets.client");
    private static final Logger EXTENDED_CLIENT_LOG = LoggerFactory.getLogger("packets.extended-client");
    private static final Logger SERVER_LOG = LoggerFactory.getLogger("packets.server");
    private static final Logger UNKNOWN_LOG = LoggerFactory.getLogger("packets.unknown");

    private PacketLog() {}

    public static void client(Object packet) {
        write(CLIENT_LOG, "[C]", packet);
    }

    public static void extendedClient(Object packet) {
        write(EXTENDED_CLIENT_LOG, "[C EX]", packet);
    }

    public static void server(Object packet, boolean extended) {
        write(SERVER_LOG, extended ? "[S EX]" : "[S]", packet);
    }

    /** One the client sends and the server does not answer yet. */
    public static void unknown(String name) {
        UNKNOWN_LOG.info("[C] unimplemented {}", name);
    }

    public static boolean isOn() {
        return CLIENT_LOG.isDebugEnabled();
    }

    /** All kinds, until the server stops. One left out by its own level stays out. */
    public static void turn(boolean on) {
        final LoggingSystem levels = LoggingSystem.get(PacketLog.class.getClassLoader());
        Stream.of(CLIENT_LOG, EXTENDED_CLIENT_LOG, SERVER_LOG, UNKNOWN_LOG)
                .forEach(kind -> levels.setLogLevel(kind.getName(), on ? LogLevel.DEBUG : LogLevel.OFF));
    }

    private static void write(Logger kind, String mark, Object packet) {
        // Asked for every packet; the logger of the single one only when its kind is on.
        if (kind.isDebugEnabled()) {
            final String name = packet.getClass().getSimpleName();
            LoggerFactory.getLogger(kind.getName() + "." + name).debug("{} {}", mark, name);
        }
    }
}
