/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory;

import app.l2nx.highfive.entity.actor.Player;

/** Who may take part in a territory war, as the Mercenary Captains tell it on their pages. */
public final class TerritoryFighters {
    private static final int LEVEL = 40;
    private static final int CLASS_LEVEL = 2;

    private TerritoryFighters() {}

    public static boolean admit(Player player) {
        return (player.getLevel() >= LEVEL) && (player.getPlayerClass().level() >= CLASS_LEVEL);
    }
}
