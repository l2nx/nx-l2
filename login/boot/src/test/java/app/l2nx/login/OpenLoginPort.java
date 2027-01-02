/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.login;

/** The port of a running login server whose settings ask for port 0. */
public final class OpenLoginPort {
    private OpenLoginPort() {}

    public static int of(LoginServer server) {
        return server.clientPort();
    }
}
