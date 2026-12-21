/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.gslink;

import java.util.Locale;

/** One normalization for both servers: the game server sends the login it got, the login server looks it up. */
public final class Logins {
    private Logins() {}

    /** In the root locale: a Turkish default locale would turn {@code I} into a dotless {@code ı}. */
    public static String normalize(String login) {
        return login.toLowerCase(Locale.ROOT);
    }
}
