/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.zone;

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.zone.type.TownZone;
import app.l2nx.highfive.managers.TownManager;

public final class Towns {
    private Towns() {}

    /** @return the id of the town the object is in, 0 outside of all */
    public static int idAt(WorldObject object) {
        final TownZone town = TownManager.getTown(object.getX(), object.getY(), object.getZ());
        return town == null ? 0 : town.getTownId();
    }
}
