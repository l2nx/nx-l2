/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.NPC.Nottingale;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.managers.AirShipManager;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.scripts.quests.Q10273_GoodDayToFly.Q10273_GoodDayToFly;
import java.util.Map;

/**
 * Nottingale AI
 * @author xban1x
 */
public class Nottingale extends Script {
    // NPC
    private static final int NOTTINGALE = 32627;

    // Misc
    private static final Location GOOD_DAY_TO_FLY = new Location(-184545, 243120, 1581);
    private static final Map<String, Location> PLACES = Map.of(
            "32627-05.html", new Location(-192361, 254528, 3598),
            "32627-06.html", new Location(-174600, 219711, 4424),
            "32627-07.html", new Location(-181989, 208968, 4424),
            "32627-08.html", new Location(-252898, 235845, 5343),
            "32627-09.html", new Location(-212819, 209813, 4288),
            "32627-10.html", new Location(-246899, 251918, 4352));

    public Nottingale() {
        addStartNpc(NOTTINGALE);
        addTalkId(NOTTINGALE);
        addFirstTalkId(NOTTINGALE);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        String htmltext = null;
        switch (event) {
            case "32627-02.html":
            case "32627-03.html":
            case "32627-04.html": {
                if (player.getClan() != null) {
                    if (player.hasAccess(ClanAccess.ACCESS_AIRSHIP)
                            && AirShipManager.getInstance().hasAirShipLicense(player.getClanId())
                            && !AirShipManager.getInstance().hasAirShip(player.getClanId())) {
                        htmltext = event;
                    } else {
                        final QuestState qs = player.getQuestState(Q10273_GoodDayToFly.class.getSimpleName());
                        if ((qs != null) && qs.isCompleted()) {
                            htmltext = event;
                        } else {
                            Radar.flag(player, GOOD_DAY_TO_FLY.getX(), GOOD_DAY_TO_FLY.getY(), GOOD_DAY_TO_FLY.getZ());
                            htmltext = "32627-01.html";
                        }
                    }
                } else {
                    final QuestState qs = player.getQuestState(Q10273_GoodDayToFly.class.getSimpleName());
                    if ((qs != null) && qs.isCompleted()) {
                        htmltext = event;
                    } else {
                        Radar.flag(player, GOOD_DAY_TO_FLY.getX(), GOOD_DAY_TO_FLY.getY(), GOOD_DAY_TO_FLY.getZ());
                        htmltext = "32627-01.html";
                    }
                }
                break;
            }
            case "32627-05.html":
            case "32627-06.html":
            case "32627-07.html":
            case "32627-08.html":
            case "32627-09.html":
            case "32627-10.html": {
                final Location place = PLACES.get(event);
                Radar.mark(player, place.getX(), place.getY(), place.getZ());
                htmltext = event;
                break;
            }
        }

        return htmltext;
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        return npc.getId() + ".html";
    }
}
