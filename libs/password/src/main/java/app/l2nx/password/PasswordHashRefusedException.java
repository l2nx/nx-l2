/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.password;

/** Nothing was hashed: too many hashes are waiting, or the threads are shut down. */
public final class PasswordHashRefusedException extends RuntimeException {
    PasswordHashRefusedException(Throwable cause) {
        super("Too many password hashes are waiting", cause);
    }
}
