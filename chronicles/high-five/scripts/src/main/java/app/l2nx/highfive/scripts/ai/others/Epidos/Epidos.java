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
package app.l2nx.highfive.scripts.ai.others.Epidos;

import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * The four forms of Epidos call minions by how fast they lose health, leave when nobody fights them, and one that dies in its lair
 * opens a way out.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class Epidos implements Script {
    /** Each with the minion it calls. */
    private static final Map<Integer, Integer> MINIONS = Map.of(25609, 25605, 25610, 25606, 25611, 25607, 25612, 25608);

    private static final Location LAIR = new Location(-45474, 247450, -13994);
    private static final int SIZE_OF_THE_LAIR = 2000;
    private static final int TELEPORTATION_CUBE = 32376;
    private static final Location PLACE_OF_THE_CUBE = new Location(-45482, 246277, -14184);
    private static final Duration BETWEEN_CALLS = Duration.ofSeconds(10);
    private static final Duration PATIENCE = Duration.ofMinutes(10);

    private final NpcAi ai;
    private final Spawns spawns;
    private final Timers timers;

    private final ScriptState<Fight> fights = ScriptState.of(Fight.class, Fight::new);

    private static final class Fight {
        private double healthAtTheLastCall;
    }

    @Override
    public void register(ScriptRegistration on) {
        MINIONS.forEach((epidos, minion) ->
                on.npc(epidos).spawn(npc -> appear(npc, minion)).kill(kill -> openTheWayOut(kill.npc())));
    }

    private void appear(Npc epidos, int minion) {
        final Fight fight = fights.of(epidos);
        fight.healthAtTheLastCall = epidos.getMaxHp();
        final TimerScope scope = timers.with(epidos);
        scope.every(BETWEEN_CALLS, () -> call(epidos, minion, fight));
        scope.every(PATIENCE, () -> {
            if (ai.intentionOf(epidos) == Intention.ACTIVE) {
                spawns.despawn(epidos);
            }
        });
    }

    private void call(Npc epidos, int minion, Fight fight) {
        if (epidos.isDead() || (ClockBridge.random().nextInt(1000) <= 250)) {
            return;
        }
        final int lost = (int) (((fight.healthAtTheLastCall - epidos.getCurrentHp()) * 100) / epidos.getMaxHp());
        final int called = calledFor(lost, spawns.minionsOf(epidos).size());
        for (int i = 0; i < called; i++) {
            spawns.spawnMinion(epidos, minion);
        }
        fight.healthAtTheLastCall = epidos.getCurrentHp();
    }

    /** @param lost percent of its health since the last call; without a loss it calls as many as after a great one */
    private static int calledFor(int lost, int standing) {
        if ((lost > 5) && (lost <= 15) && (standing <= 9)) {
            return 3;
        }
        if ((((lost > 1) && (lost <= 5)) || ((lost > 15) && (lost <= 30))) && (standing <= 6)) {
            return 6;
        }
        return standing == 0 ? 11 : 0;
    }

    private void openTheWayOut(Npc epidos) {
        if (epidos.isInsideRadius3D(LAIR, SIZE_OF_THE_LAIR)) {
            spawns.spawn(TELEPORTATION_CUBE, PLACE_OF_THE_CUBE);
        }
    }
}
