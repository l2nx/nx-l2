/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.TerritoryWard;
import java.util.List;

/** Where the wards are while the war goes on; before and after it none is shown. */
public record TerritoryWardsShown(List<Ward> wards) implements ViewEvent {
    public static TerritoryWardsShown now() {
        final TerritoryWarManager war = TerritoryWarManager.getInstance();
        return new TerritoryWardsShown(
                war.isTWInProgress()
                        ? war.getAllTerritoryWards().stream().map(Ward::of).toList()
                        : List.of());
    }

    /** A ward stands somewhere, or a player carries it; one that does neither is at 0, 0, 0. */
    public record Ward(int territoryId, int x, int y, int z) {
        private static Ward of(TerritoryWard ward) {
            final Creature at = ward.getNpc() != null ? ward.getNpc() : ward.getPlayer();
            return at == null
                    ? new Ward(ward.getTerritoryId(), 0, 0, 0)
                    : new Ward(ward.getTerritoryId(), at.getX(), at.getY(), at.getZ());
        }
    }
}
