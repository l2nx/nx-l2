/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.account.model;

import app.l2nx.highfive.security.ClientHardware;

/** @param hardware {@code null} when no client of the account has reported any */
public record StoredAccount(long primePoints, ClientHardware hardware) {
    public static final StoredAccount NONE = new StoredAccount(0, null);
}
