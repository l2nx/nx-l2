/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;
import lombok.Builder;

/** The entrances of the seeds of Gracia, on the map. */
public record SeedsShown(List<Entrance> entrances) implements ViewEvent {
    public SeedsShown {
        entrances = List.copyOf(entrances);
    }

    /** @param stage how far the players have come with it; each seed counts its own */
    @Builder(toBuilder = true)
    public record Entrance(Seed seed, int x, int y, int z, int stage) {}

    public enum Seed {
        DESTRUCTION,
        INFINITY
    }
}
