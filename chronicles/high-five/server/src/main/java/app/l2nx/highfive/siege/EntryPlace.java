/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.entity.zone.type.ResidenceZone;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.world.view.StandingView.SiegeSide;

/**
 * Where a character comes into the game that was saved in a castle, a fortress or a clan hall. While it was away the siege may
 * have ended and the owner changed, and a server that died has not saved whom it had sent out.
 */
public final class EntryPlace {
    private EntryPlace() {}

    /** Before the client learns the place: a stranger never stands inside, not for a moment. */
    public static void settle(Player player) {
        WorldPartition.assertOwner();
        if (!isForbidden(player)) {
            return;
        }
        final Location town = MapRegionData.getInstance().getTeleToLocation(player, TeleportWhereType.TOWN);
        if (town != null) {
            player.setXYZ(town.getX(), town.getY(), town.getZ());
        }
    }

    /**
     * On the ground of a running siege only its defenders may enter the game. In a residence with an owner so may the clan
     * that owns it, and who takes part in its siege; nobody can tell a guest from who was left behind.
     */
    public static boolean isForbidden(Player player) {
        WorldPartition.assertOwner();
        if (player.isGM() || comesBackToItsInstance(player)) {
            return false;
        }
        for (ZoneType zone : ZoneManager.getInstance().getZones(player.getX(), player.getY(), player.getZ())) {
            if ((zone instanceof SiegeZone siege) && siege.isActive()) {
                if (SiegeSides.of(player, siege.getSiegeObjectId()) != SiegeSide.DEFENDER) {
                    return true;
                }
            } else if ((zone instanceof ResidenceZone residence) && isStranger(player, residence)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isStranger(Player player, ResidenceZone residence) {
        final int owner = residence.ownerClanId();
        return (owner != 0)
                && (player.getClanId() != owner)
                && (SiegeSides.of(player, residence.getResidenceId()) == null);
    }

    private static boolean comesBackToItsInstance(Player player) {
        return GeneralConfig.RESTORE_PLAYER_INSTANCE
                && (InstanceManager.getInstance().getPlayer(player.getObjectId()) > 0);
    }
}
