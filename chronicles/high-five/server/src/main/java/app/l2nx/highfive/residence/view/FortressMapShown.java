/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;
import lombok.Builder;

/** @param barracksTaken for each of them, in the order of the map; none is outside a siege */
@Builder(toBuilder = true)
public record FortressMapShown(int fortressId, boolean underSiege, int barracks, List<Boolean> barracksTaken)
        implements ViewEvent {
    public FortressMapShown {
        barracksTaken = List.copyOf(barracksTaken);
    }
}
