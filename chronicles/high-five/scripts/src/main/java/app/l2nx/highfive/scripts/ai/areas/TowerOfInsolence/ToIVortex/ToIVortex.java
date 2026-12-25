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
package app.l2nx.highfive.scripts.ai.areas.TowerOfInsolence.ToIVortex;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.movement.Movements;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * The dimension vortices of the Tower of Insolence take a stone for a floor, and they and the merchants beside them sell
 * stones.
 *
 * @author Plim
 */
@RequiredArgsConstructor
public final class ToIVortex implements Script {
    private static final int KEPLON = 30949;
    private static final int EUCLIE = 30950;
    private static final int PITHGON = 30951;
    private static final int DIMENSION_VORTEX_1 = 30952;
    private static final int DIMENSION_VORTEX_2 = 30953;
    private static final int DIMENSION_VORTEX_3 = 30954;

    private static final int GREEN_DIMENSION_STONE = 4401;
    private static final int BLUE_DIMENSION_STONE = 4402;
    private static final int RED_DIMENSION_STONE = 4403;
    private static final int PRICE_OF_A_STONE = 10_000;
    private static final Map<String, Integer> STONES =
            Map.of("GREEN", GREEN_DIMENSION_STONE, "BLUE", BLUE_DIMENSION_STONE, "RED", RED_DIMENSION_STONE);

    private static final Map<String, Floor> FLOORS = Map.of(
            "1", new Floor(new Location(114356, 13423, -5096), GREEN_DIMENSION_STONE),
            "2", new Floor(new Location(114666, 13380, -3608), GREEN_DIMENSION_STONE),
            "3", new Floor(new Location(111982, 16028, -2120), GREEN_DIMENSION_STONE),
            "4", new Floor(new Location(114636, 13413, -640), BLUE_DIMENSION_STONE),
            "5", new Floor(new Location(114152, 19902, 928), BLUE_DIMENSION_STONE),
            "6", new Floor(new Location(117131, 16044, 1944), BLUE_DIMENSION_STONE),
            "7", new Floor(new Location(113026, 17687, 2952), RED_DIMENSION_STONE),
            "8", new Floor(new Location(115571, 13723, 3960), RED_DIMENSION_STONE),
            "9", new Floor(new Location(114649, 14144, 4976), RED_DIMENSION_STONE),
            "10", new Floor(new Location(118507, 16605, 5984), RED_DIMENSION_STONE));

    private final Items items;
    private final Movements movements;

    private record Floor(Location place, int stone) {}

    @Override
    public void register(ScriptRegistration on) {
        final NpcHooks npcs =
                on.npc(KEPLON, EUCLIE, PITHGON, DIMENSION_VORTEX_1, DIMENSION_VORTEX_2, DIMENSION_VORTEX_3);
        FLOORS.forEach((link, floor) -> npcs.link(link, click -> send(click, floor)));
        STONES.forEach((link, stone) -> npcs.link(link, click -> sell(click, stone)));
    }

    private void send(Click click, Floor floor) {
        if (items.take(click.player(), floor.stone(), 1)) {
            movements.teleportNear(click.player(), floor.place());
        } else {
            click.open("no-stones.htm");
        }
    }

    private void sell(Click click, int stone) {
        final Exchanged outcome = items.exchange(click.player(), Items.adena(PRICE_OF_A_STONE), Items.item(stone, 1));
        if (outcome == Exchanged.NOT_ENOUGH) {
            click.open(click.npc().getId() + "no-adena.htm");
        }
    }
}
