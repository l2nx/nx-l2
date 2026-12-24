/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.model.RadarMarkers;
import app.l2nx.highfive.message.model.RadarMarkers.Marker;
import app.l2nx.highfive.message.view.RadarChanged;
import app.l2nx.highfive.message.view.RadarChanged.Change;

/** Shows a player the way to places. */
public final class Radar {
    private static final ComponentKey<MapAllowed> MAP_ALLOWED = ComponentKey.of(MapAllowed.class);

    private Radar() {}

    private record MapAllowed() {}

    public static void mark(Player player, int x, int y, int z) {
        RadarMarkers marked = RadarMarkers.KEY.get(player);
        if (marked == null) {
            marked = new RadarMarkers();
            RadarMarkers.KEY.attach(player, marked);
        }

        final Marker marker = Marker.builder().x(x).y(y).z(z).build();
        marked.getMarkers().add(marker);
        show(player, Change.FLAGS_REMOVED, marker);
        show(player, Change.ARROW_SHOWN, marker);
    }

    /** Where the client has a map only for who may see it, as on Hellbound. */
    public static void allowMap(Player player) {
        MAP_ALLOWED.attach(player, new MapAllowed());
    }

    public static boolean isMapAllowed(Player player) {
        return MAP_ALLOWED.get(player) != null;
    }

    /** A flag on the map, without an arrow; nothing remembers it. */
    public static void flag(Player player, int x, int y, int z) {
        show(player, Change.FLAG_SHOWN, Marker.builder().x(x).y(y).z(z).build());
    }

    /** The client is told in any case, also of a place that was never marked. */
    public static void unmark(Player player, int x, int y, int z) {
        final Marker marker = Marker.builder().x(x).y(y).z(z).build();
        final RadarMarkers marked = RadarMarkers.KEY.get(player);
        if (marked != null) {
            marked.getMarkers().remove(marker);
            if (marked.getMarkers().isEmpty()) {
                RadarMarkers.KEY.detach(player);
            }
        }
        show(player, Change.ARROW_REMOVED, marker);
    }

    public static void clear(Player player) {
        final RadarMarkers marked = RadarMarkers.KEY.get(player);
        if (marked != null) {
            RadarMarkers.KEY.detach(player);
            marked.getMarkers().forEach(marker -> show(player, Change.FLAGS_REMOVED, marker));
        }
    }

    private static void show(Player player, Change change, Marker marker) {
        player.getPort()
                .emit(RadarChanged.builder()
                        .change(change)
                        .x(marker.x())
                        .y(marker.y())
                        .z(marker.z())
                        .build());
    }
}
