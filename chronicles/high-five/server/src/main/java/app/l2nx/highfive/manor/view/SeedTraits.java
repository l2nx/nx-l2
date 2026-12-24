/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.manor.view;

import app.l2nx.highfive.mechanics.siege.manor.Seed;

/**
 * @param level of the monsters the seed grows on
 * @param reward1 what the crop is sold for, by the choice of the castle; like {@code reward2}
 */
public record SeedTraits(int level, int reward1, int reward2) {
    static SeedTraits of(Seed seed) {
        return new SeedTraits(seed.getLevel(), seed.getReward(1), seed.getReward(2));
    }
}
