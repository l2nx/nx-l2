/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;
import lombok.Builder;

/** Who owns the clan halls that are sold at auctions, on the map. */
public record ClanHallsShown(List<Row> halls) implements ViewEvent {
    public ClanHallsShown {
        halls = List.copyOf(halls);
    }

    /** @param owner the name of the clan, {@code null} for none, as {@code leader}; grade from 1, less for a hall that is taken in a siege */
    @Builder(toBuilder = true)
    public record Row(int hallId, String owner, String leader, int grade) {}
}
