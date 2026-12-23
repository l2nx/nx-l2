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
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.entity.zone.type.NpcSpawnTerritory;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExServerPrimitive;
import java.awt.Color;
import java.awt.Polygon;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

/**
 * Small typo fix by Zoey76 24/02/2011
 */
public class AdminZone implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {"admin_zone_check", "admin_zone_visual", "admin_zone_visual_clear"};

    /** A packet holds about 1,500 lines, and in some places of the datapack the zones have almost 2,000 together. */
    private static final int DRAWINGS = 4;

    private static final int FAR_BELOW = -16000;

    @Override
    public boolean onCommand(String command, Player activeChar) {
        if (activeChar == null) {
            return false;
        }

        final StringTokenizer st = new StringTokenizer(command, " ");
        final String actualCommand = st.nextToken(); // Get actual command

        // String val = "";
        // if (st.countTokens() >= 1) {val = st.nextToken();}

        if (actualCommand.equalsIgnoreCase("admin_zone_check")) {
            showHtml(activeChar);
            activeChar.sendSysMessage(
                    "MapRegion: x:" + MapRegionData.getInstance().getMapRegionX(activeChar.getX()) + " y:"
                            + MapRegionData.getInstance().getMapRegionY(activeChar.getY()) + " ("
                            + MapRegionData.getInstance().getMapRegionLocId(activeChar) + ")");
            getGeoRegionXY(activeChar);
            activeChar.sendSysMessage(
                    "Closest Town: " + MapRegionData.getInstance().getClosestTownName(activeChar));

            // Prevent exit instance variable deletion.
            if (!activeChar.isInInstance()) {
                Location loc;
                loc = MapRegionData.getInstance().getTeleToLocation(activeChar, TeleportWhereType.CASTLE);
                activeChar.sendSysMessage(
                        "TeleToLocation (Castle): x:" + loc.getX() + " y:" + loc.getY() + " z:" + loc.getZ());
                loc = MapRegionData.getInstance().getTeleToLocation(activeChar, TeleportWhereType.CLANHALL);
                activeChar.sendSysMessage(
                        "TeleToLocation (ClanHall): x:" + loc.getX() + " y:" + loc.getY() + " z:" + loc.getZ());
                loc = MapRegionData.getInstance().getTeleToLocation(activeChar, TeleportWhereType.SIEGEFLAG);
                activeChar.sendSysMessage(
                        "TeleToLocation (SiegeFlag): x:" + loc.getX() + " y:" + loc.getY() + " z:" + loc.getZ());
                loc = MapRegionData.getInstance().getTeleToLocation(activeChar, TeleportWhereType.TOWN);
                activeChar.sendSysMessage(
                        "TeleToLocation (Town): x:" + loc.getX() + " y:" + loc.getY() + " z:" + loc.getZ());
            }
        } else if (actualCommand.equalsIgnoreCase("admin_zone_visual")) {
            final String next = st.nextToken();
            if (next.equalsIgnoreCase("all")) {
                final List<Polygon> outlines = new ArrayList<>();
                for (ZoneType zone : ZoneManager.getInstance().getZones(activeChar)) {
                    outlines.add(zone.getZone().outline());
                }
                for (NpcSpawnTerritory territory : ZoneManager.getInstance().getSpawnTerritories(activeChar)) {
                    outlines.add(territory.outline());
                }
                draw(activeChar, outlines);
                showHtml(activeChar);
            } else {
                final int zoneId = Integer.parseInt(next);
                draw(
                        activeChar,
                        List.of(ZoneManager.getInstance()
                                .getZoneById(zoneId)
                                .getZone()
                                .outline()));
            }
        } else if (actualCommand.equalsIgnoreCase("admin_zone_visual_clear")) {
            draw(activeChar, List.of());
            showHtml(activeChar);
        }

        return true;
    }

    /** Draws the outlines at the height of the game master, who alone sees them, in place of those drawn before. */
    private static void draw(Player gameMaster, List<Polygon> outlines) {
        final List<ExServerPrimitive> drawings = new ArrayList<>();
        for (int i = 0; i < DRAWINGS; i++) {
            final ExServerPrimitive drawing =
                    new ExServerPrimitive("Zones" + i, gameMaster.getX(), gameMaster.getY(), FAR_BELOW);
            // The client keeps the old drawing when the new one is empty.
            drawing.addLine(
                    Color.BLACK,
                    gameMaster.getX(),
                    gameMaster.getY(),
                    FAR_BELOW,
                    gameMaster.getX(),
                    gameMaster.getY(),
                    FAR_BELOW);
            drawings.add(drawing);
        }

        final int z = gameMaster.getZ();
        int drawn = 0;
        for (Polygon outline : outlines) {
            for (int from = 0; from < outline.npoints; from++) {
                final int to = (from + 1) % outline.npoints;
                drawings.get(drawn++ % DRAWINGS)
                        .addLine(
                                Color.GREEN,
                                outline.xpoints[from],
                                outline.ypoints[from],
                                z,
                                outline.xpoints[to],
                                outline.ypoints[to],
                                z);
            }
        }
        drawings.forEach(gameMaster::sendPacket);
    }

    private void showHtml(Player activeChar) {
        final String htmContent = HtmCache.getInstance().getHtm(activeChar, "data/html/admin/zone.htm");
        final HtmlDialog adminReply = new HtmlDialog();
        adminReply.setHtml(htmContent);
        adminReply.replace(
                "%PEACE%", (activeChar.isInsideZone(ZoneId.PEACE) ? "<font color=\"LEVEL\">YES</font>" : "NO"));
        adminReply.replace("%PVP%", (activeChar.isInsideZone(ZoneId.PVP) ? "<font color=\"LEVEL\">YES</font>" : "NO"));
        adminReply.replace(
                "%SIEGE%", (activeChar.isInsideZone(ZoneId.SIEGE) ? "<font color=\"LEVEL\">YES</font>" : "NO"));
        adminReply.replace(
                "%TOWN%", (activeChar.isInsideZone(ZoneId.TOWN) ? "<font color=\"LEVEL\">YES</font>" : "NO"));
        adminReply.replace(
                "%CASTLE%", (activeChar.isInsideZone(ZoneId.CASTLE) ? "<font color=\"LEVEL\">YES</font>" : "NO"));
        adminReply.replace(
                "%FORT%", (activeChar.isInsideZone(ZoneId.FORT) ? "<font color=\"LEVEL\">YES</font>" : "NO"));
        adminReply.replace("%HQ%", (activeChar.isInsideZone(ZoneId.HQ) ? "<font color=\"LEVEL\">YES</font>" : "NO"));
        adminReply.replace(
                "%CLANHALL%", (activeChar.isInsideZone(ZoneId.CLAN_HALL) ? "<font color=\"LEVEL\">YES</font>" : "NO"));
        adminReply.replace(
                "%LAND%", (activeChar.isInsideZone(ZoneId.LANDING) ? "<font color=\"LEVEL\">YES</font>" : "NO"));
        adminReply.replace(
                "%NOLAND%", (activeChar.isInsideZone(ZoneId.NO_LANDING) ? "<font color=\"LEVEL\">YES</font>" : "NO"));
        adminReply.replace(
                "%NOSUMMON%",
                (activeChar.isInsideZone(ZoneId.NO_SUMMON_FRIEND) ? "<font color=\"LEVEL\">YES</font>" : "NO"));
        adminReply.replace(
                "%WATER%", (activeChar.isInsideZone(ZoneId.WATER) ? "<font color=\"LEVEL\">YES</font>" : "NO"));
        adminReply.replace(
                "%SWAMP%", (activeChar.isInsideZone(ZoneId.SWAMP) ? "<font color=\"LEVEL\">YES</font>" : "NO"));
        adminReply.replace(
                "%DANGER%", (activeChar.isInsideZone(ZoneId.DANGER_AREA) ? "<font color=\"LEVEL\">YES</font>" : "NO"));
        adminReply.replace(
                "%NOSTORE%", (activeChar.isInsideZone(ZoneId.NO_STORE) ? "<font color=\"LEVEL\">YES</font>" : "NO"));
        adminReply.replace(
                "%SCRIPT%", (activeChar.isInsideZone(ZoneId.SCRIPT) ? "<font color=\"LEVEL\">YES</font>" : "NO"));

        final StringBuilder zones = new StringBuilder(100);
        for (ZoneType zone : ZoneManager.getInstance().getZones(activeChar)) {
            if (zone.getName() != null) {
                zones.append(zone.getName());
                if (zone.getId() < 300000) {
                    zones.append(" (");
                    zones.append(zone.getId());
                    zones.append(')');
                }
                zones.append("<br1>");
            } else {
                zones.append(zone.getId());
            }
            zones.append(' ');
        }

        for (NpcSpawnTerritory territory : ZoneManager.getInstance().getSpawnTerritories(activeChar)) {
            zones.append(territory.getName());
            zones.append("<br1>");
        }

        adminReply.replace("%ZLIST%", zones.toString());
        activeChar.showHtml(adminReply);
    }

    private void getGeoRegionXY(Player activeChar) {
        final int worldX = activeChar.getX();
        final int worldY = activeChar.getY();
        final int geoX = (((worldX - -327680) >> 4) >> 11) + 10;
        final int geoY = (((worldY - -262144) >> 4) >> 11) + 10;
        activeChar.sendSysMessage("GeoRegion: " + geoX + "_" + geoY);
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }
}
