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
package app.l2nx.highfive.scripts.ai.others.DelusionTeleport;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.type.TownZone;
import app.l2nx.highfive.managers.TownManager;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.script.CharacterValue;
import java.util.HashMap;
import java.util.Map;

/**
 * Chambers of Delusion teleport AI.
 * @author GKR
 */
public class DelusionTeleport extends Script {
    // NPCs
    private static final int[] NPCS = {
        32484, // Pathfinder Worker
        32658, // Guardian of Eastern Seal
        32659, // Guardian of Western Seal
        32660, // Guardian of Southern Seal
        32661, // Guardian of Northern Seal
        32662, // Guardian of Great Seal
        32663, // Guardian of Tower of Seal
    };

    // Location
    private static final Location[] HALL_LOCATIONS = {
        new Location(-114597, -152501, -6750), new Location(-114589, -154162, -6750)
    };

    // Player Variables
    private static final CharacterValue CAME_FROM = CharacterValue.named("DelusionTeleport", "town");

    private static final Map<Integer, Location> RETURN_LOCATIONS = new HashMap<>();

    static {
        RETURN_LOCATIONS.put(0, new Location(43835, -47749, -792)); // Undefined origin, return to Rune
        RETURN_LOCATIONS.put(7, new Location(-14023, 123677, -3112)); // Gludio
        RETURN_LOCATIONS.put(8, new Location(18101, 145936, -3088)); // Dion
        RETURN_LOCATIONS.put(10, new Location(80905, 56361, -1552)); // Oren
        RETURN_LOCATIONS.put(14, new Location(42772, -48062, -792)); // Rune
        RETURN_LOCATIONS.put(15, new Location(108469, 221690, -3592)); // Heine
        RETURN_LOCATIONS.put(17, new Location(85991, -142234, -1336)); // Schuttgart
    }

    private DelusionTeleport() {
        addStartNpc(NPCS);
        addTalkId(NPCS);
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        if (npc.getId() == NPCS[0]) // Pathfinder Worker
        {
            final TownZone town = TownManager.getTown(npc.getX(), npc.getY(), npc.getZ());
            final int townId = ((town == null) ? 0 : town.getTownId());
            CAME_FROM.set(player, townId);
            player.teleToLocation(getRandomEntry(HALL_LOCATIONS), false);
        } else {
            final int townId = (int) CAME_FROM.of(player);
            player.teleToLocation(RETURN_LOCATIONS.get(townId), true);
            CAME_FROM.set(player, 0);
        }

        return super.onTalk(npc, player);
    }

    public static void main(String[] args) {
        new DelusionTeleport();
    }
}
