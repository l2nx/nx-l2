/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.login.account;

public sealed interface AccountAuthentication {
    /** The password matched, or the account was created. */
    record Authenticated(AccountInfo account) implements AccountAuthentication {}

    enum Refused implements AccountAuthentication {
        /** A wrong password or an unknown login: a failed attempt of the player. */
        WRONG_PASSWORD,
        ACCOUNT_HELD,
        /** The database could not answer: no attempt of the player to count. */
        DATABASE_ERROR
    }
}
