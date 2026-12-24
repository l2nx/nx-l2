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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Zones.TowerOfInfinitum;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.util.LocationUtil;
import java.util.HashMap;
import java.util.Map;

/**
 * Tower Of Infinitum.
 * @author GKR
 */
public class TowerOfInfinitum extends Script {
    private static final Hellbound HELLBOUND = new Hellbound();

    // NPCs
    private static final int JERIAN = 32302;
    private static final int GK_FIRST = 32745;
    private static final int GK_LAST = 32752;

    // Skills
    private static final int PASS_SKILL = 2357;

    // Misc
    private static final Map<Integer, Location[]> TELE_COORDS = new HashMap<>();

    static {
        TELE_COORDS.put(32745, new Location[] {new Location(-22208, 277122, -13376), null});
        TELE_COORDS.put(
                32746, new Location[] {new Location(-22208, 277106, -11648), new Location(-22208, 277074, -15040)});
        TELE_COORDS.put(
                32747, new Location[] {new Location(-22208, 277120, -9920), new Location(-22208, 277120, -13376)});
        TELE_COORDS.put(
                32748, new Location[] {new Location(-19024, 277126, -8256), new Location(-22208, 277106, -11648)});
        TELE_COORDS.put(
                32749, new Location[] {new Location(-19024, 277106, -9920), new Location(-22208, 277122, -9920)});
        TELE_COORDS.put(
                32750, new Location[] {new Location(-19008, 277100, -11648), new Location(-19024, 277122, -8256)});
        TELE_COORDS.put(
                32751, new Location[] {new Location(-19008, 277100, -13376), new Location(-19008, 277106, -9920)});
        TELE_COORDS.put(
                32752, new Location[] {new Location(14602, 283179, -7500), new Location(-19008, 277100, -11648)});
    }

    public TowerOfInfinitum() {
        addStartNpc(JERIAN);
        addTalkId(JERIAN);

        for (int i = GK_FIRST; i <= GK_LAST; i++) {
            addStartNpc(i);
            addTalkId(i);
        }
    }

    private static final Location ENTER_LOCATION = new Location(-22204, 277056, -15023);

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        String htmltext = event;
        final int npcId = npc.getId();
        if (event.equalsIgnoreCase("enter") && (npcId == JERIAN)) {
            if (HELLBOUND.level() >= 11) {
                final Party party = player.getParty();
                if ((party != null) && (party.getLeaderObjectId() == player.getObjectId())) {
                    try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                        party.collectMembers(members);
                        for (Player partyMember : members) {
                            if (!LocationUtil.checkIfInRange(300, partyMember, npc, true)
                                    || !partyMember.isAffectedBySkill(PASS_SKILL)) {
                                return "32302-02.htm";
                            }
                        }
                    }

                    try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                        party.collectMembers(members);
                        for (Player partyMember : members) {
                            partyMember.teleToLocation(ENTER_LOCATION, true);
                        }
                    }

                    htmltext = null;
                } else {
                    htmltext = "32302-02a.htm";
                }
            } else {
                htmltext = "32302-02b.htm";
            }
        } else if ((event.equalsIgnoreCase("up") || event.equalsIgnoreCase("down"))
                && (npcId >= GK_FIRST)
                && (npcId <= GK_LAST)) {
            final int direction = event.equalsIgnoreCase("up") ? 0 : 1;
            final Party party = player.getParty();
            if (party == null) {
                htmltext = "gk-noparty.htm";
            } else if (!party.isLeader(player)) {
                htmltext = "gk-noreq.htm";
            } else {
                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    party.collectMembers(members);
                    for (Player partyMember : members) {
                        if (!LocationUtil.checkIfInRange(1000, partyMember, npc, false)
                                || (Math.abs(partyMember.getZ() - npc.getZ()) > 100)) {
                            return "gk-noreq.htm";
                        }
                    }
                }

                final Location tele = TELE_COORDS.get(npcId)[direction];
                if (tele != null) {
                    try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                        party.collectMembers(members);
                        for (Player partyMember : members) {
                            partyMember.teleToLocation(tele, true);
                        }
                    }
                }

                htmltext = null;
            }
        }

        return htmltext;
    }
}
