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
package app.l2nx.highfive.scripts.ai.areas.ForgeOfTheGods;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Sight;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * A smith of the Forge of the Gods. Five minutes after a player has found it, it is somewhere else.
 *
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Rooney implements Script {
    private static final int ROONEY = 32049;
    private static final Duration BETWEEN_LINES = Duration.ofMinutes(1);
    private static final List<NpcStringId> LINES = List.of(
            NpcStringId.HURRY_HURRY,
            NpcStringId.I_AM_NOT_THAT_TYPE_OF_PERSON_WHO_STAYS_IN_ONE_PLACE_FOR_A_LONG_TIME,
            NpcStringId.IT_S_HARD_FOR_ME_TO_KEEP_STANDING_LIKE_THIS,
            NpcStringId.WHY_DON_T_I_GO_THAT_WAY_THIS_TIME);
    private static final List<Location> PLACES = List.of(
            new Location(175937, -112167, -5550),
            new Location(178896, -112425, -5860),
            new Location(180628, -115992, -6135),
            new Location(183010, -114753, -6135),
            new Location(184496, -116773, -6135),
            new Location(181857, -109491, -5865),
            new Location(178917, -107633, -5853),
            new Location(178804, -110080, -5853),
            new Location(182221, -106806, -6025),
            new Location(186488, -109715, -5915),
            new Location(183847, -119231, -3113),
            new Location(185193, -120342, -3113),
            new Location(188047, -120867, -3113),
            new Location(189734, -120471, -3113),
            new Location(188754, -118940, -3313),
            new Location(190022, -116803, -3313),
            new Location(188443, -115814, -3313),
            new Location(186421, -114614, -3313),
            new Location(185188, -113307, -3313),
            new Location(187378, -112946, -3313),
            new Location(189815, -113425, -3313),
            new Location(189301, -111327, -3313),
            new Location(190289, -109176, -3313),
            new Location(187783, -110478, -3313),
            new Location(185889, -109990, -3313),
            new Location(181881, -109060, -3695),
            new Location(183570, -111344, -3675),
            new Location(182077, -112567, -3695),
            new Location(180127, -112776, -3698),
            new Location(179155, -108629, -3695),
            new Location(176282, -109510, -3698),
            new Location(176071, -113163, -3515),
            new Location(179376, -117056, -3640),
            new Location(179760, -115385, -3640),
            new Location(177950, -119691, -4140),
            new Location(177037, -120820, -4340),
            new Location(181125, -120148, -3702),
            new Location(182212, -117969, -3352),
            new Location(186074, -118154, -3312));

    private final Speech speech;
    private final Movements movements;
    private final Spawns spawns;
    private final Timers timers;

    private final ScriptState<Stay> stays = ScriptState.of(Stay.class, Stay::new);

    private static final class Stay {
        private boolean found;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.whenLoaded(() -> spawns.spawn(ROONEY, anyPlace()));
        on.npc(ROONEY).sees(this::greet);
    }

    private void greet(Sight sight) {
        final Npc rooney = sight.npc();
        final Stay stay = stays.of(rooney);
        if (stay.found || !sight.seen().isPlayer()) {
            return;
        }
        stay.found = true;
        speech.say(rooney, NpcStringId.WELCOME);
        final TimerScope goodbye = timers.with(rooney);
        for (int i = 0; i < LINES.size(); i++) {
            final NpcStringId line = LINES.get(i);
            goodbye.after(BETWEEN_LINES.multipliedBy(i + 1L), () -> speech.say(rooney, line));
        }
        goodbye.after(BETWEEN_LINES.multipliedBy(LINES.size() + 1L), () -> {
            stay.found = false;
            movements.teleport(rooney, anyPlace());
        });
    }

    private static Location anyPlace() {
        return PLACES.get(ClockBridge.random().nextInt(PLACES.size()));
    }
}
