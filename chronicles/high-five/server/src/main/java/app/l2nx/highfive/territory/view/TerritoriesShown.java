/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.managers.TerritoryWarManager;
import java.time.Instant;
import java.util.List;

/** @param start of the war: of the next one, or of the one that goes on */
public record TerritoriesShown(List<TerritoryView> territories, Instant start) implements ViewEvent {
    public static TerritoriesShown now() {
        return new TerritoriesShown(
                TerritoryView.all(),
                Instant.ofEpochMilli(TerritoryWarManager.getInstance().getTWStartTimeInMillis()));
    }
}
