/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.model;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.recipe.WorkshopOffer;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

/** The pieces a player still waits for, all from one recipe and one master. */
@Getter
@Setter
@RequiredArgsConstructor
public final class CraftOrder {
    public static final ComponentKey<CraftOrder> KEY = ComponentKey.of(CraftOrder.class);

    /** The player crafts for itself. */
    public static final int NO_MASTER = 0;

    private final int masterHandle;
    /** Without a master the price says nothing. */
    private final WorkshopOffer offer;

    private int left = 1;
    /** The player knows that nothing more can be ordered. */
    private boolean toldFull;

    public boolean isSameAs(CraftOrder other) {
        return (masterHandle == other.masterHandle) && offer.equals(other.offer);
    }
}
