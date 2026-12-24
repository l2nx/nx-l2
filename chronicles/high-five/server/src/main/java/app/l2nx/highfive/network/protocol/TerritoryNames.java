/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.territory.view.TerritoryView;
import app.l2nx.highfive.territory.view.TerritoryWarShown;
import app.l2nx.highfive.territory.view.TerritoryWarShown.Owner;
import java.util.Locale;

/** What both clients read of a territory as a text. */
public final class TerritoryNames {
    private static final Owner NOBODY = new Owner("No Owner", "No Owner", "No Ally");

    private TerritoryNames() {}

    /** The key the client looks the name up by. */
    public static String of(TerritoryView territory) {
        return territory.castle().toLowerCase(Locale.ROOT) + "_dominion";
    }

    public static Owner ownerOf(TerritoryWarShown event) {
        return event.owner() == null ? NOBODY : event.owner();
    }
}
