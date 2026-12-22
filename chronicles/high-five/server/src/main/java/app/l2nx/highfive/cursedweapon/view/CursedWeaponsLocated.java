/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.cursedweapon.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;
import lombok.Builder;

/** Where the cursed weapons are that have appeared, on the map. */
public record CursedWeaponsLocated(List<Place> places) implements ViewEvent {
    public CursedWeaponsLocated {
        places = List.copyOf(places);
    }

    /** @param held whether a player holds it; else it lies on the ground */
    @Builder(toBuilder = true)
    public record Place(int itemTemplateId, boolean held, int x, int y, int z) {}
}
