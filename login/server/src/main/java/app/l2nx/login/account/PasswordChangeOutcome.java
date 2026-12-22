/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.login.account;

public enum PasswordChangeOutcome {
    CHANGED,
    /** One of the two passwords is empty, or no client could send the new one. */
    INVALID,
    WRONG_CURRENT_PASSWORD,
    FAILED
}
