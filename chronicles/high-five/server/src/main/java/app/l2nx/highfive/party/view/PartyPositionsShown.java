/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.Location;
import java.util.List;

/** Where the members are, for the map. */
public record PartyPositionsShown(List<Place> places) implements ViewEvent {
    public PartyPositionsShown {
        places = List.copyOf(places);
    }

    public record Place(int handle, Location location) {}
}
