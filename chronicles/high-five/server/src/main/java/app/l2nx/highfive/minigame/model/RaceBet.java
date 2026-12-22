/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame.model;

import app.l2nx.highfive.entity.ComponentKey;

/**
 * The monster race ticket a player fills in before buying it.
 * @param price place in the price list of the race manager, from 1; 0 while not chosen
 */
public record RaceBet(int lane, int price) {
    public static final ComponentKey<RaceBet> KEY = ComponentKey.of(RaceBet.class);
}
