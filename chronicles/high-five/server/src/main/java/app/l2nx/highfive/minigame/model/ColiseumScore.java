/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame.model;

import app.l2nx.highfive.entity.ComponentKey;

/**
 * What a player adds to the record of a match of the Underground Coliseum. It is apart from {@link ColiseumFighter}:
 * a team counts from its registration, before the match starts.
 */
public record ColiseumScore(int kills, int deaths) {
    public static final ComponentKey<ColiseumScore> KEY = ComponentKey.of(ColiseumScore.class);
    public static final ColiseumScore NONE = new ColiseumScore(0, 0);
}
