/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.couple.model;

import app.l2nx.highfive.entity.ComponentKey;

/** The player is engaged or married. */
public record Bond(long couple, int partner, boolean married) {
    public static final ComponentKey<Bond> KEY = ComponentKey.of(Bond.class);
}
