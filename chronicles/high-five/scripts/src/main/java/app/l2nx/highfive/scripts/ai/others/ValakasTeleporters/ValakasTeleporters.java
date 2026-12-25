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
package app.l2nx.highfive.scripts.ai.others.ValakasTeleporters;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.GrandBoss;
import app.l2nx.highfive.entity.zone.type.BossZone;
import app.l2nx.highfive.managers.GrandBossManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.scripts.ai.bosses.Valakas.Valakas;

/**
 * @author Plim, Skache
 */
public class ValakasTeleporters extends Script {
    // NPCs
    private static final int[] NPCs = {
        31384, // Gatekeeper of Fire Dragon: Opening some doors.
        31385, // Heart of Volcano: Teleport into Lair of Valakas.
        31540, // Watcher of Valakas Klein: Teleport into Hall of Flames.
        31686, // Gatekeeper of Fire Dragon: Opens doors to Heart of Volcano.
        31687, // Gatekeeper of Fire Dragon: Opens doors to Heart of Volcano.
        31759, // Teleportation Cubic: Teleport out of Lair of Valakas.
    };

    private static final int MAX_PLAYERS = 200;

    // Items
    private static final int VACUALITE_FLOATING_STONE = 7267;
    private static final Location ENTER_HALL_OF_FLAMES = new Location(183813, -115157, -3303);
    private static final Location TELEPORT_INTO_VALAKAS_LAIR = new Location(204328, -111874, 70);
    private static final Location TELEPORT_OUT_OF_VALAKAS_LAIR = new Location(150037, -57720, -2976);

    private ValakasTeleporters() {
        addStartNpc(NPCs);
        addTalkId(NPCs);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        final QuestState qs = getQuestState(player, true);
        String htmltext = "";

        switch (event) {
            case "ENTER": {
                if (hasQuestItems(player, VACUALITE_FLOATING_STONE)) {
                    player.teleToLocation(ENTER_HALL_OF_FLAMES);
                    qs.set("allowEnter", "1");
                } else {
                    htmltext = "31540-06.htm";
                }
                break;
            }

            case "ENTER_LAIR": {
                if (valakasAI() != null) {
                    int status = GrandBossManager.getInstance().getStatus(29028);
                    if (((status == 0) || (status == 1)) && (qs.getInt("allowEnter") == 1)) {
                        if (playersInTheLair() >= MAX_PLAYERS) {
                            htmltext = "31385-03.htm";
                        } else {
                            qs.unset("allowEnter");
                            final BossZone zone = lair();
                            if (zone != null) {
                                zone.allowPlayerEntry(player, 30);
                            }

                            player.teleToLocation(
                                    TELEPORT_INTO_VALAKAS_LAIR.getX() + getRandom(600),
                                    TELEPORT_INTO_VALAKAS_LAIR.getY() + getRandom(600),
                                    TELEPORT_INTO_VALAKAS_LAIR.getZ());

                            if (status == 0) {
                                final GrandBoss valakas =
                                        GrandBossManager.getInstance().getBoss(29028);
                                valakasAI()
                                        .startQuestTimer(
                                                "VALAKAS_START_ENCOUNTER",
                                                GameSettings.RAID_BOSS
                                                        .get()
                                                        .valakas()
                                                        .gathering()
                                                        .toMillis(),
                                                valakas,
                                                null);
                                GrandBossManager.getInstance().setStatus(29028, 1);
                            }
                        }
                    } else {
                        htmltext = (status == 2) ? "31385-02.htm" : "31385-04.htm";
                    }
                } else {
                    htmltext = "31385-01.htm";
                }
                break;
            }

            case "OPEN_DOOR_1": {
                Doors.open(DoorData.getInstance().getDoor(24210004));
                break;
            }

            case "OPEN_DOOR_2": {
                Doors.open(DoorData.getInstance().getDoor(24210005));
                break;
            }

            case "OPEN_DOOR_3": {
                Doors.open(DoorData.getInstance().getDoor(24210006));
                break;
            }

            case "EXIT": {
                player.teleToLocation(
                        TELEPORT_OUT_OF_VALAKAS_LAIR.getX() + getRandom(500),
                        TELEPORT_OUT_OF_VALAKAS_LAIR.getY() + getRandom(500),
                        TELEPORT_OUT_OF_VALAKAS_LAIR.getZ());
                break;
            }
        }

        return htmltext;
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        switch (npc.getId()) {
            case 31540: // Watcher of Valakas Klein
            {
                final int players = playersInTheLair();
                if (players < 50) {
                    return "31540-01.htm";
                } else if (players < 100) {
                    return "31540-02.htm";
                } else if (players < 150) {
                    return "31540-03.htm";
                } else if (players < MAX_PLAYERS) {
                    return "31540-04.htm";
                } else {
                    return "31540-05.htm";
                }
            }
            default: {
                return npc.getId() + ".htm";
            }
        }
    }

    /** Those who are there now: who has left or died and gone to town makes room for another. */
    private static int playersInTheLair() {
        final BossZone lair = lair();
        return lair == null ? 0 : lair.getPlayersInside().size();
    }

    private static BossZone lair() {
        return GrandBossManager.getInstance().getZone(212852, -114842, -1632);
    }

    private Quest valakasAI() {
        return ScriptManager.getInstance().getScript(Valakas.class.getSimpleName());
    }

    public static void main(String[] args) {
        new ValakasTeleporters();
    }
}
