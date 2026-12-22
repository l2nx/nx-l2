/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame.model;

import app.l2nx.highfive.entity.ComponentKey;

/**
 * A player in a match of the Underground Coliseum, from its start to its end.
 * @param atPoint still in the closed room of the start, not in the arena
 */
public record ColiseumFighter(boolean atPoint) {
    public static final ComponentKey<ColiseumFighter> KEY = ComponentKey.of(ColiseumFighter.class);
}
