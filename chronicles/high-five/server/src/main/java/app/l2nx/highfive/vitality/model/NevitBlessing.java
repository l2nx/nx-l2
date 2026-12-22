/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vitality.model;

import app.l2nx.highfive.entity.ComponentKey;
import java.util.concurrent.ScheduledFuture;

/**
 * Nevit has blessed the player: the vitality counts as full and grows with every kill, and a death costs no experience.
 * The end comes while the player exists; a logout keeps the time that is left.
 */
public record NevitBlessing(ScheduledFuture<?> end) {
    public static final ComponentKey<NevitBlessing> KEY = ComponentKey.of(NevitBlessing.class);
}
