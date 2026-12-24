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
package app.l2nx.highfive.scripts.ai.others.DelusionTeleport;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.zone.Towns;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * The Pathfinder Workers lead from their towns into the hall before the Chambers of Delusion, the guardians there lead back.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class DelusionTeleport implements Script {
    private static final int PATHFINDER_WORKER = 32484;
    private static final int GUARDIAN_OF_EASTERN_SEAL = 32658;
    private static final int GUARDIAN_OF_WESTERN_SEAL = 32659;
    private static final int GUARDIAN_OF_SOUTHERN_SEAL = 32660;
    private static final int GUARDIAN_OF_NORTHERN_SEAL = 32661;
    private static final int GUARDIAN_OF_GREAT_SEAL = 32662;
    private static final int GUARDIAN_OF_TOWER_OF_SEAL = 32663;

    private static final List<Location> HALL =
            List.of(new Location(-114597, -152501, -6750), new Location(-114589, -154162, -6750));

    private static final CharacterValue CAME_FROM = CharacterValue.named("DelusionTeleport", "town");
    /** Every town with a Pathfinder Worker, and 0 for who has not come through one: they return to Rune. */
    private static final Map<Integer, Location> RETURN_TO = Map.of(
            0, new Location(43835, -47749, -792),
            7, new Location(-14023, 123677, -3112), // Gludio
            8, new Location(18101, 145936, -3088), // Dion
            10, new Location(80905, 56361, -1552), // Oren
            14, new Location(42772, -48062, -792), // Rune
            15, new Location(108469, 221690, -3592), // Heine
            17, new Location(85991, -142234, -1336)); // Schuttgart

    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(PATHFINDER_WORKER).talk(this::leadIn);
        on.npc(
                        GUARDIAN_OF_EASTERN_SEAL,
                        GUARDIAN_OF_WESTERN_SEAL,
                        GUARDIAN_OF_SOUTHERN_SEAL,
                        GUARDIAN_OF_NORTHERN_SEAL,
                        GUARDIAN_OF_GREAT_SEAL,
                        GUARDIAN_OF_TOWER_OF_SEAL)
                .talk(this::leadBack);
    }

    private void leadIn(Talk talk) {
        CAME_FROM.set(talk.player(), Towns.idAt(talk.npc()));
        movements.teleport(talk.player(), HALL.get(ClockBridge.random().nextInt(HALL.size())), 0);
    }

    private void leadBack(Talk talk) {
        final Player player = talk.player();
        movements.teleportNear(player, RETURN_TO.get((int) CAME_FROM.of(player)));
        CAME_FROM.set(player, 0);
    }
}
