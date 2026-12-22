/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive;

/** The port the system gave to a server that asked for port 0; the server shows it only to its own package. */
public final class OpenGamePort {
    private OpenGamePort() {}

    public static int of(GameServer server) {
        return server.clientPort().localAddress().getPort();
    }
}
