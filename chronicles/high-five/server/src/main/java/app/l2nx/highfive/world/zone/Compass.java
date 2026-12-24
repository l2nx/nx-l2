/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.zone;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.message.Surroundings;
import app.l2nx.highfive.message.view.SurroundingsShown;
import app.l2nx.highfive.pvp.PvpFlag;

/** Tells a player what kind of place they have come to. */
public final class Compass {
    private static final ComponentKey<Reading> READING = ComponentKey.of(Reading.class);

    private Compass() {}

    /** At each zone check, also after a teleport and in a vehicle: nothing is made while nothing changes. */
    public static void read(Player player) {
        final Surroundings now = surroundingsOf(player);
        Reading reading = READING.get(player);
        if (reading == null) {
            reading = new Reading();
            READING.attach(player, reading);
        }
        if (reading.last == now) {
            return;
        }

        if ((now == Surroundings.GENERAL) && (reading.last == Surroundings.SIEGE)) {
            flagAfterSiege(player);
        }
        reading.last = now;
        player.tell(new SurroundingsShown(now));
    }

    /** The zone itself flags who leaves during the siege; this also reaches who was inside when the siege ended. */
    private static void flagAfterSiege(Player player) {
        PvpFlag.raise(player);
    }

    private static Surroundings surroundingsOf(Player player) {
        if (player.isInsideZone(ZoneId.ALTERED)) {
            return Surroundings.ALTERED;
        }
        if (player.isInsideZone(ZoneId.SIEGE)) {
            return Surroundings.SIEGE;
        }
        if (player.isInsideZone(ZoneId.PVP)) {
            return Surroundings.PVP;
        }
        if (player.isIn7sDungeon()) {
            return Surroundings.SEVEN_SIGNS;
        }
        return player.isInsideZone(ZoneId.PEACE) || player.isInsideZone(ZoneId.NO_PVP)
                ? Surroundings.PEACE
                : Surroundings.GENERAL;
    }

    private static final class Reading {
        private Surroundings last;
    }
}
