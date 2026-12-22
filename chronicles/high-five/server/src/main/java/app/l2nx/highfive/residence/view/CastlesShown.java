/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.time.Instant;
import java.util.List;
import lombok.Builder;

/** Who owns the castles, on the map. */
public record CastlesShown(List<Row> castles) implements ViewEvent {
    public CastlesShown {
        castles = List.copyOf(castles);
    }

    /** @param owner the name of the clan, {@code null} for none */
    @Builder(toBuilder = true)
    public record Row(int castleId, String owner, int taxPercent, Instant nextSiege, boolean underSiege) {}
}
