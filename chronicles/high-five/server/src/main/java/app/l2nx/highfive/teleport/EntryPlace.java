/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.teleport;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstancePlaces;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.entity.zone.type.JailZone;
import app.l2nx.highfive.entity.zone.type.NoRestartZone;
import app.l2nx.highfive.entity.zone.type.ResidenceZone;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.managers.DimensionalRiftManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.sevensigns.SevenSignsDungeon;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.world.view.StandingView.SiegeSide;
import java.util.List;

/**
 * Where a character enters the game whose place has closed to it while it was away: a castle that has another owner, the lair of a
 * boss, a jail. Decided before the client learns the place: it loads one part of the world, not two.
 */
public final class EntryPlace {
    private static final ComponentKey<WayOut> TAKEN = ComponentKey.of(WayOut.class);

    private EntryPlace() {}

    /** Why a character did not enter the game where it was saved. */
    public enum Reason {
        JAILED,
        RELEASED,
        DUNGEON_CLOSED,
        CLOSED
    }

    /** @param line for the player, {@code null} without one */
    private record WayOut(Location place, Reason reason, ServerText line) {}

    /** Before the client learns the place. */
    public static void settle(Player player) {
        WorldPartition.assertOwner();
        final Instance left = instanceOf(player);
        final Instance instance = (left != null) && InstancePlaces.comeBack(player, left) ? left : null;
        final WayOut out = wayOut(player, instance);
        if (out == null) {
            return;
        }
        if (instance != null) {
            instance.removePlayer(player.getObjectId());
            InstancePlaces.stayOutside(player);
        }
        remember(player, out);
        player.setXYZ(out.place().getX(), out.place().getY(), out.place().getZ());
    }

    /**
     * Once more when the character is in the world, for what has closed while its client loaded: whoever holds that back may
     * wait for a siege to begin.
     */
    public static void leaveWhatHasClosedSince(Player player) {
        WorldPartition.assertOwner();
        final Location outside = InstancePlaces.closedSince(player);
        final WayOut out =
                outside == null ? wayOut(player, instanceOf(player)) : new WayOut(outside, Reason.CLOSED, null);
        if (out != null) {
            remember(player, out);
            player.teleToLocation(out.place());
        }
        final WayOut taken = TAKEN.get(player);
        if ((taken != null) && (taken.line() != null)) {
            player.tell(taken.line());
        }
    }

    /** @return {@code null} for a character that is where it was saved */
    public static Reason reasonOf(Player player) {
        WorldPartition.assertOwner();
        final WayOut taken = TAKEN.get(player);
        return taken == null ? null : taken.reason();
    }

    private static void remember(Player player, WayOut out) {
        TAKEN.attach(player, out);
        if (out.reason() == Reason.DUNGEON_CLOSED) {
            SevenSignsDungeon.setInside(player, false);
        }
    }

    /** @param instance the one it comes back to, {@code null} for none */
    private static WayOut wayOut(Player player, Instance instance) {
        final List<ZoneType> zones = ZoneManager.getInstance().getZones(player.getX(), player.getY(), player.getZ());
        final boolean inJail = (instance == null) && zones.stream().anyMatch(JailZone.class::isInstance);
        if (player.isJailed()) {
            return inJail ? null : new WayOut(JailZone.getLocationIn(), Reason.JAILED, null);
        }
        if (player.isGM()) {
            return null;
        }
        if (inJail) {
            return new WayOut(JailZone.getLocationOut(), Reason.RELEASED, null);
        }
        final ServerText refusal = SevenSigns.getInstance().refusalOfTheDungeon(player);
        final Location town = refusal == null ? null : town(player);
        if (town != null) {
            return new WayOut(town, Reason.DUNGEON_CLOSED, refusal);
        }
        final Location place = instance == null ? wayOutOf(zones, player) : wayOutOf(zones, instance, player);
        return place == null ? null : new WayOut(place, Reason.CLOSED, null);
    }

    private static Location wayOutOf(List<ZoneType> zones, Player player) {
        for (ZoneType zone : zones) {
            if (isForbidden(zone, player)) {
                return town(player);
            }
            final Location place = zone.isEnabled() ? zone.wayOutAtEntry(player) : null;
            if (place != null) {
                return place;
            }
        }
        final DimensionalRiftManager rift = DimensionalRiftManager.getInstance();
        return rift.checkIfInRiftZone(player.getX(), player.getY(), player.getZ(), false) ? rift.waitingRoom() : null;
    }

    /** An instance has its places to itself: of what lies there in the open world only the time away counts. */
    private static Location wayOutOf(List<ZoneType> zones, Instance instance, Player player) {
        for (ZoneType zone : zones) {
            final Location place =
                    (zone instanceof NoRestartZone) && zone.isEnabled() ? zone.wayOutAtEntry(player) : null;
            if (place != null) {
                final Location exit = instance.getExitLoc();
                return exit == null ? place : exit;
            }
        }
        return null;
    }

    /**
     * On the ground of a running siege only its defenders may enter the game, in a residence with an owner only they and the
     * clan that owns it. Nobody can tell a guest from who was left behind.
     */
    private static boolean isForbidden(ZoneType zone, Player player) {
        if ((zone instanceof SiegeZone siege) && siege.isActive()) {
            return SiegeSides.of(player, siege.getSiegeObjectId()) != SiegeSide.DEFENDER;
        }
        return (zone instanceof ResidenceZone residence) && isStranger(player, residence);
    }

    private static boolean isStranger(Player player, ResidenceZone residence) {
        final int owner = residence.ownerClanId();
        return (owner != 0)
                && (player.getClanId() != owner)
                && (SiegeSides.of(player, residence.getResidenceId()) != SiegeSide.DEFENDER);
    }

    private static Location town(Player player) {
        return MapRegionData.getInstance().getTeleToLocation(player, TeleportWhereType.TOWN);
    }

    private static Instance instanceOf(Player player) {
        if (!GeneralConfig.RESTORE_PLAYER_INSTANCE) {
            return null;
        }
        final InstanceManager instances = InstanceManager.getInstance();
        final int id = instances.getPlayer(player.getObjectId());
        // The open world is an instance there too, with the number 0.
        return id > 0 ? instances.getInstance(id) : null;
    }
}
