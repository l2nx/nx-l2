/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.instancezone;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldPartition;

/**
 * Where a character in an instance is. The instance knows the place inside, and forgets it with everything else when it
 * closes or the server goes down; stored is a place of the open world, which outlives both.
 */
public final class InstancePlaces {
    private static final ComponentKey<Outside> OUTSIDE = ComponentKey.of(Outside.class);

    private InstancePlaces() {}

    /** Of a character that stands inside already and is not in the world yet. */
    private record Outside(Location place) {}

    /** @param standsAt what is stored of a player in the open world */
    public static ILocational toSave(Player player, ILocational standsAt) {
        WorldPartition.assertOwner();
        final Instance instance = instanceOf(player);
        if (instance != null) {
            return instance.placeOutside(player);
        }
        final Outside outside = OUTSIDE.get(player);
        return outside == null ? standsAt : outside.place();
    }

    /** The character leaves the game, and may come back while the instance lives. */
    public static void leave(Player player, ILocational standsAt) {
        WorldPartition.assertOwner();
        final Instance instance = instanceOf(player);
        if (instance != null) {
            instance.rememberPlace(player.getObjectId(), standsAt);
        }
    }

    /** @return whether the character stands in the instance again, where it left it */
    public static boolean comeBack(Player player, Instance instance) {
        WorldPartition.assertOwner();
        final Location inside = instance.rememberedPlace(player.getObjectId());
        if (inside == null) {
            instance.removePlayer(player.getObjectId());
            return false;
        }
        OUTSIDE.attach(player, new Outside(new Location(player.getX(), player.getY(), player.getZ())));
        player.setXYZ(inside.getX(), inside.getY(), inside.getZ());
        return true;
    }

    /** The character does not come back to its instance after all. */
    public static void stayOutside(Player player) {
        WorldPartition.assertOwner();
        OUTSIDE.detach(player);
    }

    /** @return where the character goes whose instance has closed while its client loaded, {@code null} for any other */
    public static Location closedSince(Player player) {
        WorldPartition.assertOwner();
        final Outside outside = OUTSIDE.get(player);
        OUTSIDE.detach(player);
        return (outside == null) || (instanceOf(player) != null) ? null : outside.place();
    }

    private static Instance instanceOf(Player player) {
        // 0 is the open world, an instance like the others.
        return player.getInstanceId() > 0 ? InstanceManager.getInstance().getInstance(player.getInstanceId()) : null;
    }
}
