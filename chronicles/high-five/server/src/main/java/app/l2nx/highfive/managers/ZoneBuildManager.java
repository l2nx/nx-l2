/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.AdminCommandHandler;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExServerPrimitive;
import app.l2nx.highfive.partition.BackgroundTasks;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.awt.Color;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

/**
 * @author Mobius
 */
@Slf4j
@SingleWriter
public class ZoneBuildManager {

    private static final String HTML_DELETE_BUTTON =
            "<button value=\"Delete\" action=\"bypass -h admin_zone_build_delete %d\" width=65 height=21 back=\"L2UI_CT1.Button_DF_Down\" fore=\"L2UI_CT1.Button_DF\">";

    // By the object id of the builder.
    private final Int2ObjectMap<List<Location>> playerLocations = new Int2ObjectLinkedOpenHashMap<>();

    public void addPoint(Player player, Location location) {
        WorldPartition.assertOwner();
        playerLocations
                .computeIfAbsent(player.getObjectId(), _ -> new ArrayList<>())
                .add(location);
        player.sendMessage("Point saved " + location);
        displayZones(player);

        AdminCommandHandler.getInstance().onCommand(player, "admin_zone_build", false);
    }

    private void displayZones(Player player) {
        final List<Location> locations = playerLocations.get(player.getObjectId());
        if ((locations != null) && !locations.isEmpty()) {
            int packetCount = 1;
            ExServerPrimitive packet = new ExServerPrimitive(
                    "ZoneBuilder" + packetCount,
                    locations.get(0).getX(),
                    locations.get(0).getY(),
                    65535 + locations.get(0).getZ());
            packet.addPoint(
                    "0",
                    Color.RED,
                    true,
                    locations.get(0).getX(),
                    locations.get(0).getY(),
                    locations.get(0).getZ());
            for (int i = 1; i < locations.size(); i++) {
                if ((i % 10) == 0) {
                    packetCount++;
                    player.sendPacket(packet);
                    packet = new ExServerPrimitive(
                            "ZoneBuilder" + packetCount,
                            locations.get(i - 1).getX(),
                            locations.get(i - 1).getY(),
                            65535 + locations.get(i - 1).getZ());
                }

                packet.addPoint(
                        String.valueOf(i),
                        Color.RED,
                        true,
                        locations.get(i).getX(),
                        locations.get(i).getY(),
                        locations.get(i).getZ());
                packet.addLine(
                        Color.GREEN,
                        locations.get(i - 1).getX(),
                        locations.get(i - 1).getY(),
                        locations.get(i - 1).getZ(),
                        locations.get(i).getX(),
                        locations.get(i).getY(),
                        locations.get(i).getZ());
            }

            player.sendPacket(packet);
        }
    }

    public String getPathsForHtml(Player player) {
        WorldPartition.assertOwner();
        final List<Location> locations = playerLocations.get(player.getObjectId());
        if ((locations != null) && !locations.isEmpty()) {
            final StringBuilder sb = new StringBuilder(locations.size() * 50);
            sb.append("<table width=300>");
            for (int i = 0; i < locations.size(); i++) {
                final Location location = locations.get(i);
                sb.append("<tr>");
                sb.append("<td width=20>" + i + "</td>");
                sb.append("<td width=120>" + "X: " + location.getX() + " Y: " + location.getY() + " Z: "
                        + location.getZ() + "</td>");
                sb.append("<td width=80>" + String.format(HTML_DELETE_BUTTON, i) + "</td>");
                sb.append("</tr>");
            }
            sb.append("</table>");
            return sb.toString();
        }

        return "";
    }

    public void clearZone(Player player) {
        WorldPartition.assertOwner();
        final List<Location> locations = playerLocations.remove(player.getObjectId());
        if ((locations != null) && !locations.isEmpty()) {
            int packetCount = 1;
            ExServerPrimitive packet =
                    new ExServerPrimitive("ZoneBuilder" + packetCount, player.getX(), player.getY(), -16000);
            packet.addPoint(Color.GREEN, 0, 0, Short.MIN_VALUE);
            for (int i = 1; i < locations.size(); i++) {
                if ((i % 10) == 0) {
                    packetCount++;
                    player.sendPacket(packet);
                    packet = new ExServerPrimitive(
                            "ZoneBuilder" + packetCount,
                            locations.get(i - 1).getX(),
                            locations.get(i - 1).getY(),
                            -16000);
                    packet.addPoint(Color.GREEN, 0, 0, Short.MIN_VALUE);
                }
            }

            player.sendPacket(packet);
        }
    }

    public void buildZone(Player player) {
        WorldPartition.assertOwner();
        final List<Location> locations = playerLocations.get(player.getObjectId());
        if ((locations == null) || locations.isEmpty()) {
            player.sendMessage("No path entries to save.");
            return;
        }

        final long currentTime = ClockBridge.wallMillis();
        final String fileName = "data/zones/" + player.getName() + "-" + currentTime + ".xml";
        final StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append(
                "<list enabled=\"true\" xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" xsi:noNamespaceSchemaLocation=\"../xsd/zones.xsd\">\n");
        sb.append("\t<zone name=\"")
                .append(player.getName())
                .append("_Zone_")
                .append(currentTime)
                .append("\" type=\"ScriptZone\" shape=\"NPoly\" minZ=\"")
                .append(locations.get(0).getZ() - 1000)
                .append("\" maxZ=\"")
                .append(locations.get(0).getZ() + 1000)
                .append("\">\n");

        for (Location location : locations) {
            sb.append("\t\t<node X=\"")
                    .append(location.getX())
                    .append("\" Y=\"")
                    .append(location.getY())
                    .append("\" />\n");
        }

        sb.append("\t</zone>\n");
        sb.append("</list>");

        final String zone = sb.toString();
        BackgroundTasks.execute(() -> {
            try {
                Files.writeString(Path.of(fileName), zone);
            } catch (IOException e) {
                log.warn("Failed to save zone file {}", fileName, e);
                WorldPartition.offer(() -> player.sendMessage("Failed to save zone: " + e.getMessage()));
                return;
            }
            WorldPartition.offer(() -> {
                player.sendMessage("Zone saved at " + fileName);
                AdminCommandHandler.getInstance().onCommand(player, "admin_zone_build_clear", false);
            });
        });
    }

    public void deleteEntry(Player player, int entry) {
        WorldPartition.assertOwner();
        final List<Location> locations = playerLocations.get(player.getObjectId());
        if ((locations == null) || (entry < 0) || (entry >= locations.size())) {
            return;
        }

        final List<Location> modifiedLocations = new ArrayList<>();
        for (int i = 0; i < locations.size(); i++) {
            if (i != entry) {
                modifiedLocations.add(locations.get(i));
            }
        }

        if (modifiedLocations.size() <= 1) {
            clearZone(player);
        } else {
            playerLocations.put(player.getObjectId(), modifiedLocations);
            displayZones(player);
        }
    }

    public static ZoneBuildManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final ZoneBuildManager INSTANCE = new ZoneBuildManager();
    }
}
