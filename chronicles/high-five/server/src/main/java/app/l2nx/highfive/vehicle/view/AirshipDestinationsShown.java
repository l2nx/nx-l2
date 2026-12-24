/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;
import lombok.Builder;

/** @param dock the number under which the client knows the place of the dock */
public record AirshipDestinationsShown(int dock, List<Destination> destinations) implements ViewEvent {
    public AirshipDestinationsShown {
        destinations = List.copyOf(destinations);
    }

    /** @param number what the client answers with */
    @Builder(toBuilder = true)
    public record Destination(int number, int fuel, int x, int y, int z) {}
}
