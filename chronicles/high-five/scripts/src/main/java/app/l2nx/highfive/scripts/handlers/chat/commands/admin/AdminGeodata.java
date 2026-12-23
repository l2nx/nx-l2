/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import app.l2nx.engine.geo.classic.geodata.Direction;
import app.l2nx.engine.geo.classic.geodata.Geodata;
import app.l2nx.engine.geo.classic.geodata.Tile;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.GeoEngineConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.handler.AdminCommandHandler;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.reload.Reload;
import app.l2nx.highfive.reload.Reloads;
import app.l2nx.highfive.util.GeoUtils;
import app.l2nx.highfive.util.HtmlUtil;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.StringTokenizer;
import lombok.extern.slf4j.Slf4j;

/**
 * @author Mobius, -Nemesiss-, HorridoJoho
 */
@Slf4j
public class AdminGeodata implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {
        "admin_geo_pos",
        "admin_geo_spawn_pos",
        "admin_geo_can_move",
        "admin_geo_can_see",
        "admin_geogrid",
        "admin_geomap",
        "admin_geomap_reload",
        "admin_geocell",
        "admin_geosave",
        "admin_geosaveall",
        "admin_geoenablenorth",
        "admin_en",
        "admin_geodisablenorth",
        "admin_dn",
        "admin_geoenablesouth",
        "admin_es",
        "admin_geodisablesouth",
        "admin_ds",
        "admin_geoenableeast",
        "admin_ee",
        "admin_geodisableeast",
        "admin_de",
        "admin_geoenablewest",
        "admin_ew",
        "admin_geodisablewest",
        "admin_dw",
        "admin_geoedit",
        "admin_ge"
    };

    @Override
    public boolean onCommand(String command, Player activeChar) {
        final StringTokenizer st = new StringTokenizer(command, " ");
        final String actualCommand = st.nextToken();
        switch (actualCommand.toLowerCase()) {
            case "admin_geo_pos": {
                final int worldX = activeChar.getX();
                final int worldY = activeChar.getY();
                final int worldZ = activeChar.getZ();
                final int geoX = Geodata.toGeoX(worldX);
                final int geoY = Geodata.toGeoY(worldY);
                if (Geo.geodata().covers(geoX, geoY)) {
                    activeChar.sendSysMessage("WorldX: " + worldX + ", WorldY: " + worldY + ", WorldZ: " + worldZ
                            + ", GeoX: " + geoX + ", GeoY: " + geoY + ", GeoZ: "
                            + Geo.height(worldX, worldY, worldZ));
                } else {
                    activeChar.sendSysMessage("There is no geodata at this position.");
                }
                break;
            }
            case "admin_geo_spawn_pos": {
                final int worldX = activeChar.getX();
                final int worldY = activeChar.getY();
                final int worldZ = activeChar.getZ();
                final int geoX = Geodata.toGeoX(worldX);
                final int geoY = Geodata.toGeoY(worldY);
                if (Geo.geodata().covers(geoX, geoY)) {
                    activeChar.sendSysMessage("WorldX: " + worldX + ", WorldY: " + worldY + ", WorldZ: " + worldZ
                            + ", GeoX: " + geoX + ", GeoY: " + geoY + ", GeoZ: "
                            + Geo.height(worldX, worldY, worldZ));
                } else {
                    activeChar.sendSysMessage("There is no geodata at this position.");
                }
                break;
            }
            case "admin_geo_can_move": {
                final WorldObject target = activeChar.getTarget();
                if (target != null) {
                    if (Geo.canSee(activeChar, target)) {
                        activeChar.sendSysMessage("Can move beeline.");
                    } else {
                        activeChar.sendSysMessage("Can not move beeline!");
                    }
                } else {
                    activeChar.tell(MessageKey.INVALID_TARGET);
                }
                break;
            }
            case "admin_geo_can_see": {
                final WorldObject target = activeChar.getTarget();
                if (target != null) {
                    if (Geo.canSee(activeChar, target)) {
                        activeChar.sendSysMessage("Can see target.");
                    } else {
                        activeChar.tell(MessageKey.CANNOT_SEE_TARGET);
                    }
                } else {
                    activeChar.tell(MessageKey.INVALID_TARGET);
                }
                break;
            }
            case "admin_geogrid": {
                if (!st.hasMoreTokens() || !st.nextToken().equalsIgnoreCase("off")) {
                    GeoUtils.debugGrid(activeChar);
                } else {
                    GeoUtils.hideDebugGrid(activeChar);
                }
                break;
            }
            case "admin_geomap": {
                final int x = ((activeChar.getX() - World.WORLD_X_MIN) >> 15) + World.TILE_X_MIN;
                final int y = ((activeChar.getY() - World.WORLD_Y_MIN) >> 15) + World.TILE_Y_MIN;
                activeChar.sendSysMessage(
                        "GeoMap: " + x + "_" + y + " (" + ((x - World.TILE_ZERO_COORD_X) * World.TILE_SIZE) + ","
                                + ((y - World.TILE_ZERO_COORD_Y) * World.TILE_SIZE) + " to "
                                + ((((x - World.TILE_ZERO_COORD_X) * World.TILE_SIZE) + World.TILE_SIZE) - 1) + ","
                                + ((((y - World.TILE_ZERO_COORD_Y) * World.TILE_SIZE) + World.TILE_SIZE) - 1) + ")");
                break;
            }
            case "admin_geomap_reload": {
                final int x;
                final int y;
                if (st.hasMoreTokens()) {
                    try {
                        final String[] split = st.nextToken().split("_");
                        x = Integer.parseInt(split[0]);
                        y = Integer.parseInt(split[1]);
                    } catch (Exception e) {
                        activeChar.sendSysMessage("Could not parse geomap_reload command parameters.");
                        return false;
                    }
                } else {
                    x = ((activeChar.getX() - World.WORLD_X_MIN) >> 15) + World.TILE_X_MIN;
                    y = ((activeChar.getY() - World.WORLD_Y_MIN) >> 15) + World.TILE_Y_MIN;
                }

                final String map = "GeoMap " + x + "_" + y;
                Reloads.getInstance()
                        .request(
                                map,
                                new TileReload(Geo.geodata(), x, y),
                                () -> activeChar.sendSysMessage(map + " reloaded successfully."),
                                reason -> activeChar.sendSysMessage(map + " not reloaded. " + reason));
                break;
            }
            case "admin_geocell": {
                final int geoX = Geodata.toGeoX(activeChar.getX());
                final int geoY = Geodata.toGeoY(activeChar.getY());
                final int geoZ = Geo.geodata().nearestZ(geoX, geoY, activeChar.getZ());
                final int worldX = Geodata.toWorldX(geoX);
                final int worldY = Geodata.toWorldY(geoY);
                activeChar.sendSysMessage(
                        "GeoCell: " + geoX + ", " + geoY + ". XYZ (" + worldX + ", " + worldY + ", " + geoZ + ")");
                break;
            }
            case "admin_geosave": {
                // Create the saves directory if it does not exist.
                final Path savesDir = GeoEngineConfig.GEOEDIT_PATH;
                try {
                    Files.createDirectories(savesDir);
                } catch (IOException e) {
                    activeChar.sendSysMessage("Could not create output directory.");
                    return false;
                }

                final int x = ((activeChar.getX() - World.WORLD_X_MIN) >> 15) + World.TILE_X_MIN;
                final int y = ((activeChar.getY() - World.WORLD_Y_MIN) >> 15) + World.TILE_Y_MIN;
                if (Geo.geodata().hasTile(x, y)) {
                    saveTile(activeChar, x, y);
                } else {
                    activeChar.sendSysMessage("Could not find region: " + x + "_" + y);
                }
                break;
            }
            case "admin_geosaveall": {
                // Create the saves directory if it does not exist.
                final Path savesDir = GeoEngineConfig.GEOEDIT_PATH;
                try {
                    Files.createDirectories(savesDir);
                } catch (IOException e) {
                    activeChar.sendSysMessage("Could not create output directory.");
                    return false;
                }

                int count = 0;
                for (int x = World.TILE_X_MIN; x <= World.TILE_X_MAX; x++) {
                    for (int y = World.TILE_Y_MIN; y <= World.TILE_Y_MAX; y++) {
                        if (Geo.geodata().hasTile(x, y) && saveTile(activeChar, x, y)) {
                            count++;
                        }
                    }
                }

                activeChar.sendSysMessage("Saved " + count + " regions.");
                break;
            }
            case "admin_geoenablenorth":
            case "admin_en": {
                final int geoX =
                        st.hasMoreTokens() ? Integer.parseInt(st.nextToken()) : Geodata.toGeoX(activeChar.getX());
                final int geoY =
                        st.hasMoreTokens() ? Integer.parseInt(st.nextToken()) : Geodata.toGeoY(activeChar.getY());
                if (Geo.geodata().covers(geoX, geoY)) {
                    Geo.geodata().open(geoX, geoY, activeChar.getZ(), Direction.NORTH);
                    if (!actualCommand.contains("geo")) {
                        AdminCommandHandler.getInstance().onCommand(activeChar, "admin_ge " + geoX + " " + geoY, false);
                    }
                } else {
                    activeChar.sendSysMessage("There is no geodata at this position.");
                }
                break;
            }
            case "admin_geodisablenorth":
            case "admin_dn": {
                final int geoX =
                        st.hasMoreTokens() ? Integer.parseInt(st.nextToken()) : Geodata.toGeoX(activeChar.getX());
                final int geoY =
                        st.hasMoreTokens() ? Integer.parseInt(st.nextToken()) : Geodata.toGeoY(activeChar.getY());
                if (Geo.geodata().covers(geoX, geoY)) {
                    Geo.geodata().close(geoX, geoY, activeChar.getZ(), Direction.NORTH);
                    if (!actualCommand.contains("geo")) {
                        AdminCommandHandler.getInstance().onCommand(activeChar, "admin_ge " + geoX + " " + geoY, false);
                    }
                } else {
                    activeChar.sendSysMessage("There is no geodata at this position.");
                }
                break;
            }
            case "admin_geoenablesouth":
            case "admin_es": {
                final int geoX =
                        st.hasMoreTokens() ? Integer.parseInt(st.nextToken()) : Geodata.toGeoX(activeChar.getX());
                final int geoY =
                        st.hasMoreTokens() ? Integer.parseInt(st.nextToken()) : Geodata.toGeoY(activeChar.getY());
                if (Geo.geodata().covers(geoX, geoY)) {
                    Geo.geodata().open(geoX, geoY, activeChar.getZ(), Direction.SOUTH);
                    if (!actualCommand.contains("geo")) {
                        AdminCommandHandler.getInstance().onCommand(activeChar, "admin_ge " + geoX + " " + geoY, false);
                    }
                } else {
                    activeChar.sendSysMessage("There is no geodata at this position.");
                }
                break;
            }
            case "admin_geodisablesouth":
            case "admin_ds": {
                final int geoX =
                        st.hasMoreTokens() ? Integer.parseInt(st.nextToken()) : Geodata.toGeoX(activeChar.getX());
                final int geoY =
                        st.hasMoreTokens() ? Integer.parseInt(st.nextToken()) : Geodata.toGeoY(activeChar.getY());
                if (Geo.geodata().covers(geoX, geoY)) {
                    Geo.geodata().close(geoX, geoY, activeChar.getZ(), Direction.SOUTH);
                    if (!actualCommand.contains("geo")) {
                        AdminCommandHandler.getInstance().onCommand(activeChar, "admin_ge " + geoX + " " + geoY, false);
                    }
                } else {
                    activeChar.sendSysMessage("There is no geodata at this position.");
                }
                break;
            }
            case "admin_geoenableeast":
            case "admin_ee": {
                final int geoX =
                        st.hasMoreTokens() ? Integer.parseInt(st.nextToken()) : Geodata.toGeoX(activeChar.getX());
                final int geoY =
                        st.hasMoreTokens() ? Integer.parseInt(st.nextToken()) : Geodata.toGeoY(activeChar.getY());
                if (Geo.geodata().covers(geoX, geoY)) {
                    Geo.geodata().open(geoX, geoY, activeChar.getZ(), Direction.EAST);
                    if (!actualCommand.contains("geo")) {
                        AdminCommandHandler.getInstance().onCommand(activeChar, "admin_ge " + geoX + " " + geoY, false);
                    }
                } else {
                    activeChar.sendSysMessage("There is no geodata at this position.");
                }
                break;
            }
            case "admin_geodisableeast":
            case "admin_de": {
                final int geoX =
                        st.hasMoreTokens() ? Integer.parseInt(st.nextToken()) : Geodata.toGeoX(activeChar.getX());
                final int geoY =
                        st.hasMoreTokens() ? Integer.parseInt(st.nextToken()) : Geodata.toGeoY(activeChar.getY());
                if (Geo.geodata().covers(geoX, geoY)) {
                    Geo.geodata().close(geoX, geoY, activeChar.getZ(), Direction.EAST);
                    if (!actualCommand.contains("geo")) {
                        AdminCommandHandler.getInstance().onCommand(activeChar, "admin_ge " + geoX + " " + geoY, false);
                    }
                } else {
                    activeChar.sendSysMessage("There is no geodata at this position.");
                }
                break;
            }
            case "admin_geoenablewest":
            case "admin_ew": {
                final int geoX =
                        st.hasMoreTokens() ? Integer.parseInt(st.nextToken()) : Geodata.toGeoX(activeChar.getX());
                final int geoY =
                        st.hasMoreTokens() ? Integer.parseInt(st.nextToken()) : Geodata.toGeoY(activeChar.getY());
                if (Geo.geodata().covers(geoX, geoY)) {
                    Geo.geodata().open(geoX, geoY, activeChar.getZ(), Direction.WEST);
                    if (!actualCommand.contains("geo")) {
                        AdminCommandHandler.getInstance().onCommand(activeChar, "admin_ge " + geoX + " " + geoY, false);
                    }
                } else {
                    activeChar.sendSysMessage("There is no geodata at this position.");
                }
                break;
            }
            case "admin_geodisablewest":
            case "admin_dw": {
                final int geoX =
                        st.hasMoreTokens() ? Integer.parseInt(st.nextToken()) : Geodata.toGeoX(activeChar.getX());
                final int geoY =
                        st.hasMoreTokens() ? Integer.parseInt(st.nextToken()) : Geodata.toGeoY(activeChar.getY());
                if (Geo.geodata().covers(geoX, geoY)) {
                    Geo.geodata().close(geoX, geoY, activeChar.getZ(), Direction.WEST);
                    if (!actualCommand.contains("geo")) {
                        AdminCommandHandler.getInstance().onCommand(activeChar, "admin_ge " + geoX + " " + geoY, false);
                    }
                } else {
                    activeChar.sendSysMessage("There is no geodata at this position.");
                }
                break;
            }
            case "admin_geoedit": {
                String content = HtmCache.getInstance().getHtm(activeChar, "data/html/admin/geoedit.htm");

                // Follow player heading.
                final int direction = getPlayerDirection(activeChar);
                switch (direction) {
                    case 0: // North.
                    {
                        content = content.replace("%N%", "N");
                        content = content.replace("%E%", "E");
                        content = content.replace("%S%", "S");
                        content = content.replace("%W%", "W");
                        break;
                    }
                    case 1: // East.
                    {
                        content = content.replace("%N%", "E");
                        content = content.replace("%E%", "S");
                        content = content.replace("%S%", "W");
                        content = content.replace("%W%", "N");
                        break;
                    }
                    case 2: // South.
                    {
                        content = content.replace("%N%", "S");
                        content = content.replace("%E%", "W");
                        content = content.replace("%S%", "N");
                        content = content.replace("%W%", "E");
                        break;
                    }
                    default: // West.
                    {
                        content = content.replace("%N%", "W");
                        content = content.replace("%E%", "N");
                        content = content.replace("%S%", "E");
                        content = content.replace("%W%", "S");
                        break;
                    }
                }

                final int geoRadius = 9;
                final int geoX = Geodata.toGeoX(activeChar.getX());
                final int geoY = Geodata.toGeoY(activeChar.getY());
                final int playerZ = activeChar.getZ();
                for (int dx = -geoRadius; dx <= geoRadius; ++dx) {
                    for (int dy = -geoRadius; dy <= geoRadius; ++dy) {
                        final int translatedDx;
                        final int translatedDy;
                        switch (direction) {
                            case 0: // North.
                            {
                                translatedDx = dx;
                                translatedDy = dy;
                                break;
                            }
                            case 1: // East.
                            {
                                translatedDx = dy;
                                translatedDy = -dx;
                                break;
                            }
                            case 2: // South.
                            {
                                translatedDx = -dx;
                                translatedDy = -dy;
                                break;
                            }
                            default: // West.
                            {
                                translatedDx = -dy;
                                translatedDy = dx;
                                break;
                            }
                        }

                        final int gx = geoX + dx;
                        final int gy = geoY + dy;
                        content = content.replace("xy_" + translatedDx + "_" + translatedDy, gx + " " + gy);

                        final int z = Geo.geodata().nearestZ(gx, gy, playerZ);
                        content = content.replace(
                                "bg_" + translatedDx + "_" + translatedDy,
                                Geo.geodata().openDirections(gx, gy, z) == Direction.ALL
                                        ? "L2UI_CH3.minibar_food"
                                        : "L2UI_CH3.minibar_arrow");
                    }
                }

                HtmlUtil.sendCBHtml(activeChar, content);
                break;
            }
            case "admin_ge": {
                if (!st.hasMoreTokens()) {
                    AdminCommandHandler.getInstance().onCommand(activeChar, "admin_geoedit", false);
                    break;
                }

                String content = HtmCache.getInstance().getHtm(activeChar, "data/html/admin/geoedit_cell.htm");

                // Follow player heading.
                final int direction = getPlayerDirection(activeChar);
                switch (direction) {
                    case 0: // North.
                    {
                        content = content.replace("%", "");
                        break;
                    }
                    case 1: // East.
                    {
                        content = content.replace("%N%", "E");
                        content = content.replace("%E%", "S");
                        content = content.replace("%S%", "W");
                        content = content.replace("%W%", "N");
                        content = content.replace("%bg_n%", "bg_e");
                        content = content.replace("%bg_e%", "bg_s");
                        content = content.replace("%bg_s%", "bg_w");
                        content = content.replace("%bg_w%", "bg_n");
                        content = content.replace("%cmd_n%", "cmd_e");
                        content = content.replace("%cmd_e%", "cmd_s");
                        content = content.replace("%cmd_s%", "cmd_w");
                        content = content.replace("%cmd_w%", "cmd_n");
                        break;
                    }
                    case 2: // South.
                    {
                        content = content.replace("%N%", "S");
                        content = content.replace("%E%", "W");
                        content = content.replace("%S%", "N");
                        content = content.replace("%W%", "E");
                        content = content.replace("%bg_n%", "bg_s");
                        content = content.replace("%bg_e%", "bg_w");
                        content = content.replace("%bg_s%", "bg_n");
                        content = content.replace("%bg_w%", "bg_e");
                        content = content.replace("%cmd_n%", "cmd_s");
                        content = content.replace("%cmd_e%", "cmd_w");
                        content = content.replace("%cmd_s%", "cmd_n");
                        content = content.replace("%cmd_w%", "cmd_e");
                        break;
                    }
                    default: // West.
                    {
                        content = content.replace("%N%", "W");
                        content = content.replace("%E%", "N");
                        content = content.replace("%S%", "E");
                        content = content.replace("%W%", "S");
                        content = content.replace("%bg_n%", "bg_w");
                        content = content.replace("%bg_e%", "bg_n");
                        content = content.replace("%bg_s%", "bg_e");
                        content = content.replace("%bg_w%", "bg_s");
                        content = content.replace("%cmd_n%", "cmd_w");
                        content = content.replace("%cmd_e%", "cmd_n");
                        content = content.replace("%cmd_s%", "cmd_e");
                        content = content.replace("%cmd_w%", "cmd_s");
                        break;
                    }
                }

                final int gx = Integer.parseInt(st.nextToken());
                final int gy = Integer.parseInt(st.nextToken());
                final int z = Geo.geodata().nearestZ(gx, gy, activeChar.getZ());
                final int openDirections = Geo.geodata().openDirections(gx, gy, z);
                if ((openDirections & Direction.NORTH) != 0) {
                    content = content.replace("bg_n", "L2UI_CH3.minibar_food");
                    content = content.replace("cmd_n", "dn " + gx + " " + gy);
                } else {
                    content = content.replace("bg_n", "L2UI_CH3.minibar_arrow");
                    content = content.replace("cmd_n", "en " + gx + " " + gy);
                }

                if ((openDirections & Direction.EAST) != 0) {
                    content = content.replace("bg_e", "L2UI_CH3.minibar_food");
                    content = content.replace("cmd_e", "de " + gx + " " + gy);
                } else {
                    content = content.replace("bg_e", "L2UI_CH3.minibar_arrow");
                    content = content.replace("cmd_e", "ee " + gx + " " + gy);
                }

                if ((openDirections & Direction.SOUTH) != 0) {
                    content = content.replace("bg_s", "L2UI_CH3.minibar_food");
                    content = content.replace("cmd_s", "ds " + gx + " " + gy);
                } else {
                    content = content.replace("bg_s", "L2UI_CH3.minibar_arrow");
                    content = content.replace("cmd_s", "es " + gx + " " + gy);
                }

                if ((openDirections & Direction.WEST) != 0) {
                    content = content.replace("bg_w", "L2UI_CH3.minibar_food");
                    content = content.replace("cmd_w", "dw " + gx + " " + gy);
                } else {
                    content = content.replace("bg_w", "L2UI_CH3.minibar_arrow");
                    content = content.replace("cmd_w", "ew " + gx + " " + gy);
                }

                HtmlUtil.sendCBHtml(activeChar, content);
                break;
            }
        }

        return true;
    }

    private boolean saveTile(Player activeChar, int x, int y) {
        final String fileName = Geodata.fileName(x, y);
        try {
            Geo.geodata().saveTile(x, y, GeoEngineConfig.GEOEDIT_PATH.resolve(fileName));
        } catch (IOException e) {
            log.warn("Could not save geodata tile {}", fileName, e);
            activeChar.sendSysMessage("Could not save region " + x + "_" + y);
            return false;
        }

        activeChar.sendSysMessage("Saved region " + x + "_" + y + " at " + fileName);
        return true;
    }

    private int getPlayerDirection(Player activeChar) {
        final int heading = activeChar.getHeading();
        if ((heading < 8192) || (heading > 57344)) {
            return 0; // North.
        } else if (heading < 24576) {
            return 1; // East.
        } else if (heading < 40960) {
            return 2; // South.
        } else {
            return 3; // West.
        }
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }

    private record TileReload(Geodata geodata, int x, int y) implements Reload<Tile> {
        @Override
        public Tile read() throws IOException {
            return geodata.readTile(x, y);
        }

        @Override
        public void swap(Tile tile) {
            geodata.putTile(x, y, tile);
        }
    }
}
