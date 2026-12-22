/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.fishing;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.fishing.Angling.CastLine;

/** For tests outside the slice; the caller is inside a pass. */
public final class FishingPlayers {
    private FishingPlayers() {}

    public static void startFishing(Player player) {
        Angling.CAST_LINE.attach(player, new CastLine(new Location(0, 0, 0)));
    }
}
