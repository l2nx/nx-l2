/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.model;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.recipe.WorkshopOffer;
import java.util.List;

/**
 * The private workshop of a player, kept while it is closed as well. It never changes: a change puts another one in its
 * place.
 * @param title {@code null} without one
 * @param offers in the order the player has set them
 */
public record Workshop(String title, List<WorkshopOffer> offers) {
    public static final ComponentKey<Workshop> KEY = ComponentKey.of(Workshop.class);

    public Workshop {
        offers = List.copyOf(offers);
    }
}
