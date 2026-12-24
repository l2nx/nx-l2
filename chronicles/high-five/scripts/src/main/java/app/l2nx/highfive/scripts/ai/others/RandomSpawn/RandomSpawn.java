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
package app.l2nx.highfive.scripts.ai.others.RandomSpawn;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * NPCs with several places appear at one drawn among them.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class RandomSpawn implements Script {
    private static final int KELTAS = 22341;
    private static final int KEYMASTER = 22361;
    private static final int TYPHOON = 25539;
    private static final int MUTATED_ELPY = 25604;

    private static final Map<Integer, List<Location>> PLACES = Map.of(
            KELTAS,
            List.of(
                    new Location(-27136, 250938, -3523),
                    new Location(-29658, 252897, -3523),
                    new Location(-27237, 251943, -3527),
                    new Location(-28868, 250113, -3479)),
            KEYMASTER,
            List.of(
                    new Location(14091, 250533, -1940),
                    new Location(15762, 252440, -2015),
                    new Location(19836, 256212, -2090),
                    new Location(21940, 254107, -2010),
                    new Location(17299, 252943, -2015)),
            TYPHOON,
            List.of(
                    new Location(-20641, 255370, -3235),
                    new Location(-16157, 250993, -3058),
                    new Location(-18269, 250721, -3151),
                    new Location(-16532, 254864, -3223),
                    new Location(-19055, 253489, -3440),
                    new Location(-9684, 254256, -3148),
                    new Location(-6209, 251924, -3189),
                    new Location(-10547, 251359, -2929),
                    new Location(-7254, 254997, -3261),
                    new Location(-4883, 253171, -3322)),
            MUTATED_ELPY,
            List.of(
                    new Location(-46080, 246368, -14183),
                    new Location(-44816, 246368, -14183),
                    new Location(-44224, 247440, -14184),
                    new Location(-44896, 248464, -14183),
                    new Location(-46064, 248544, -14183),
                    new Location(-46720, 247424, -14183)));
    /** An NPC that already stands this near to the drawn place stays where it is. */
    private static final int NEAR_ENOUGH = 200;
    /** The NPC cannot be moved in the turn in which it appears. */
    private static final Duration UNTIL_THE_MOVE = Duration.ofMillis(100);

    private final Timers timers;
    private final Movements movements;
    private final Spawns spawns;

    @Override
    public void register(ScriptRegistration on) {
        PLACES.forEach((npcId, places) -> on.npc(npcId).spawn(npc -> moveToOneOf(npc, places)));
    }

    private void moveToOneOf(Npc npc, List<Location> places) {
        final Location place = places.get(ClockBridge.random().nextInt(places.size()));
        if (!npc.isInsideRadius2D(place, NEAR_ENOUGH)) {
            spawns.moveSpawnPoint(npc, place);
            timers.with(npc).after(UNTIL_THE_MOVE, () -> movements.teleport(npc, place));
        }
    }
}
