/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.type.NoRestartZone;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.GrandBossManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.raidboss.BossFight;
import app.l2nx.highfive.scripts.ai.bosses.Baium.Baium;
import app.l2nx.highfive.util.StatSet;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Locale;
import java.util.StringTokenizer;

/**
 * @author St3eT, Skache
 */
public class AdminGrandBoss implements IAdminCommandHandler {
    private static final DateTimeFormatter RESPAWN_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final int ANTHARAS = 29068; // Antharas
    private static final int ANTHARAS_ZONE = 70050; // Antharas Nest
    private static final int VALAKAS = 29028; // Valakas
    private static final int VALAKAS_ZONE = 70052; // Valakas Nest
    private static final int BAIUM = 29020; // Baium
    private static final int BAIUM_ZONE = 70051; // Baium Nest
    private static final int QUEENANT = 29001; // Queen Ant
    private static final int ORFEN = 29014; // Orfen
    private static final int CORE = 29006; // Core
    private static final int ZAKEN = 29022; // Zaken
    private static final int ZAKEN_ZONE = 70053; // Zaken Ship
    private static final int FRINTEZZA = 29045; // Frintezza
    private static final int FRINTEZZA_ZONE = 70054; // Frintezza Hall

    private static final String[] ADMIN_COMMANDS = {
        "admin_grandboss",
        "admin_grandboss_skip",
        "admin_grandboss_respawn",
        "admin_grandboss_minions",
        "admin_grandboss_abort",
    };

    @Override
    public boolean onCommand(String command, Player activeChar) {
        final StringTokenizer st = new StringTokenizer(command, " ");
        final String actualCommand = st.nextToken();
        switch (actualCommand.toLowerCase(Locale.ROOT)) {
            case "admin_grandboss": {
                if (st.hasMoreTokens()) {
                    final int grandBossId = Integer.parseInt(st.nextToken());
                    manageHtml(activeChar, grandBossId);
                } else {
                    final HtmlDialog html = HtmlDialog.ofItem(1);
                    html.setHtml(HtmCache.getInstance().getHtm(activeChar, "data/html/admin/grandboss/grandboss.htm"));
                    activeChar.showHtml(html);
                }
                break;
            }

            case "admin_grandboss_skip": {
                if (st.hasMoreTokens()) {
                    final int grandBossId = Integer.parseInt(st.nextToken());
                    if (grandBossId == ANTHARAS) {
                        tell(
                                activeChar,
                                antharas().skipWaiting(),
                                "Antharas: Skipping waiting time ...",
                                "Antharas: You can't skip waiting time right now!");
                        manageHtml(activeChar, grandBossId);
                    } else {
                        activeChar.sendSysMessage("Wrong ID!");
                    }
                } else {
                    activeChar.sendSysMessage("Usage: //grandboss_skip Id");
                }
                break;
            }
            case "admin_grandboss_respawn": {
                if (st.hasMoreTokens()) {
                    final int grandBossId = Integer.parseInt(st.nextToken());

                    switch (grandBossId) {
                        case ANTHARAS: {
                            tell(
                                    activeChar,
                                    antharas().respawn(),
                                    "Antharas: Antharas has been respawned.",
                                    "Antharas: You can't respawn antharas while antharas is alive!");
                            manageHtml(activeChar, grandBossId);
                            break;
                        }
                        case BAIUM: {
                            baiumAi().notifyEvent("RESPAWN_BAIUM", null, activeChar);
                            manageHtml(activeChar, grandBossId);
                            break;
                        }
                        default: {
                            activeChar.sendSysMessage("Wrong ID!");
                        }
                    }
                } else {
                    activeChar.sendSysMessage("Usage: //grandboss_respawn Id");
                }
                break;
            }
            case "admin_grandboss_minions": {
                if (st.hasMoreTokens()) {
                    final int grandBossId = Integer.parseInt(st.nextToken());

                    switch (grandBossId) {
                        case ANTHARAS: {
                            tell(
                                    activeChar,
                                    antharas().removeMinions(),
                                    "Antharas: All minions have been deleted!",
                                    "Antharas: You can't despawn minions right now!");
                            break;
                        }
                        case BAIUM: {
                            baiumAi().notifyEvent("DESPAWN_MINIONS", null, activeChar);
                            break;
                        }
                        default: {
                            activeChar.sendSysMessage("Wrong ID!");
                        }
                    }
                } else {
                    activeChar.sendSysMessage("Usage: //grandboss_minions Id");
                }
                break;
            }
            case "admin_grandboss_abort":
                {
                    if (st.hasMoreTokens()) {
                        final int grandBossId = Integer.parseInt(st.nextToken());

                        switch (grandBossId) {
                            case ANTHARAS: {
                                tell(
                                        activeChar,
                                        antharas().abort(),
                                        "Antharas: Fight has been aborted!",
                                        "Antharas: You can't abort fight right now!");
                                manageHtml(activeChar, grandBossId);
                                break;
                            }
                            case BAIUM: {
                                baiumAi().notifyEvent("ABORT_FIGHT", null, activeChar);
                                manageHtml(activeChar, grandBossId);
                                break;
                            }
                            default: {
                                activeChar.sendSysMessage("Wrong ID!");
                            }
                        }
                    } else {
                        activeChar.sendSysMessage("Usage: //grandboss_abort Id");
                    }
                }
                break;
        }

        return true;
    }

    private void manageHtml(Player activeChar, int grandBossId) {
        if (Arrays.asList(ANTHARAS, VALAKAS, BAIUM, QUEENANT, ORFEN, CORE, ZAKEN, FRINTEZZA)
                .contains(grandBossId)) {
            final int bossStatus = GrandBossManager.getInstance().getStatus(grandBossId);
            NoRestartZone bossZone = null;
            String textColor = null;
            String text = null;
            String htmlPatch = null;
            int deadStatus = 0;

            switch (grandBossId) {
                case ANTHARAS: {
                    bossZone = ZoneManager.getInstance().getZoneById(ANTHARAS_ZONE, NoRestartZone.class);
                    htmlPatch = "data/html/admin/grandboss/grandboss_antharas.htm";
                    break;
                }
                case VALAKAS: {
                    bossZone = ZoneManager.getInstance().getZoneById(VALAKAS_ZONE, NoRestartZone.class);
                    htmlPatch = "data/html/admin/grandboss/grandboss_valakas.htm";
                    break;
                }
                case BAIUM: {
                    bossZone = ZoneManager.getInstance().getZoneById(BAIUM_ZONE, NoRestartZone.class);
                    htmlPatch = "data/html/admin/grandboss/grandboss_baium.htm";
                    break;
                }
                case QUEENANT: {
                    htmlPatch = "data/html/admin/grandboss/grandboss_queenant.htm";
                    break;
                }
                case ORFEN: {
                    htmlPatch = "data/html/admin/grandboss/grandboss_orfen.htm";
                    break;
                }
                case CORE: {
                    htmlPatch = "data/html/admin/grandboss/grandboss_core.htm";
                    break;
                }
                case ZAKEN: {
                    bossZone = ZoneManager.getInstance().getZoneById(ZAKEN_ZONE, NoRestartZone.class);
                    htmlPatch = "data/html/admin/grandboss/grandboss_zaken.htm";
                    break;
                }
                case FRINTEZZA: {
                    bossZone = ZoneManager.getInstance().getZoneById(FRINTEZZA_ZONE, NoRestartZone.class);
                    htmlPatch = "data/html/admin/grandboss/grandboss_frintezza.htm";
                }
            }

            if (Arrays.asList(ANTHARAS, VALAKAS, BAIUM, FRINTEZZA).contains(grandBossId)) {
                deadStatus = 3;
                switch (bossStatus) {
                    case 0: {
                        textColor = "00FF00"; // Green
                        text = "Alive";
                        break;
                    }
                    case 1: {
                        textColor = "FFFF00"; // Yellow
                        text = "Waiting";
                        break;
                    }
                    case 2: {
                        textColor = "FF9900"; // Orange
                        text = "In Fight";
                        break;
                    }
                    case 3: {
                        textColor = "FF0000"; // Red
                        text = "Dead";
                        break;
                    }
                }
            } else {
                deadStatus = 1;
                switch (bossStatus) {
                    case 0: {
                        textColor = "00FF00"; // Green
                        text = "Alive";
                        break;
                    }
                    case 1: {
                        textColor = "FF0000"; // Red
                        text = "Dead";
                        break;
                    }
                }
            }

            final StatSet info = GrandBossManager.getInstance().getStatSet(grandBossId);
            final String bossRespawn = RESPAWN_FORMAT.format(Instant.ofEpochMilli(info.getLong("respawn_time"))
                    .atZone(ClockBridge.wallClock().getZone()));
            final HtmlDialog html = HtmlDialog.ofItem(1);
            html.setHtml(HtmCache.getInstance().getHtm(activeChar, htmlPatch));
            html.replace("%bossStatus%", text);
            html.replace("%bossColor%", textColor);
            html.replace("%respawnTime%", bossStatus == deadStatus ? bossRespawn : "Already respawned!");
            html.replace(
                    "%playersInside%",
                    bossZone != null ? String.valueOf(bossZone.getPlayerCount()) : "Zone not found!");
            activeChar.showHtml(html);
        } else {
            activeChar.sendSysMessage("Wrong ID!");
        }
    }

    private static BossFight antharas() {
        return GrandBossManager.getInstance().getFight(ANTHARAS);
    }

    private static void tell(Player activeChar, boolean done, String success, String refusal) {
        activeChar.sendSysMessage(done ? success : refusal);
    }

    private Quest baiumAi() {
        return ScriptManager.getInstance().getScript(Baium.class.getSimpleName());
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }
}
