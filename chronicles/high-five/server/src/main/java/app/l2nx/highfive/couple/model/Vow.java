/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.couple.model;

import app.l2nx.highfive.entity.ComponentKey;

/** The player has asked the partner to marry and waits for the answer. */
public record Vow() {
    public static final ComponentKey<Vow> KEY = ComponentKey.of(Vow.class);
}
