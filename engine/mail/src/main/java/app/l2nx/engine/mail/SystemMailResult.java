/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.mail;

public enum SystemMailResult {
    /** The mail is in the receiver's box, sent now or by an earlier call with the same key. */
    SENT,
    REFUSED,
    /** Nothing changed; the caller may send again with the same key. */
    FAILED
}
