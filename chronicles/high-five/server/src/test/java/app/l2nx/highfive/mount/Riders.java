/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mount;

import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.MountType;

public final class Riders {
    private Riders() {}

    /** Inside a pass: the mock rides a strider of its level, called with this item. */
    public static void onAStrider(Player player, int npcId, int collar) {
        when(player.isMounted()).thenReturn(true);
        Mounts.RIDE.attach(player, new Ride(MountType.STRIDER, npcId, 1, collar));
    }
}
