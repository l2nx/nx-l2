/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.time.Duration;
import java.util.List;
import lombok.Builder;

/** Who owns the fortresses, on the map. */
public record FortressesShown(List<Row> fortresses) implements ViewEvent {
    public FortressesShown {
        fortresses = List.copyOf(fortresses);
    }

    /** @param owner the name of the clan, {@code null} for none */
    @Builder(toBuilder = true)
    public record Row(int fortressId, String owner, boolean underSiege, Duration owned) {}
}
