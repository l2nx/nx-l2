/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.couple.model;

import app.l2nx.highfive.entity.ComponentKey;

/**
 * How far an engaged player is on the way to the wedding.
 * @param given the player has asked the partner to marry
 * @param asked the partner has asked, and the player has not opened the question at the wedding manager yet
 */
public record Vows(boolean given, boolean asked) {
    public static final ComponentKey<Vows> KEY = ComponentKey.of(Vows.class);
}
