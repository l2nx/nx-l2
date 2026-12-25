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
package app.l2nx.highfive.scripts.ai.areas.PavelArchaic;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import lombok.RequiredArgsConstructor;

/**
 * Out of a broken device or golem of the Pavel Ruins two more golems may climb.
 *
 * @author Gnacik, St3eT
 */
@RequiredArgsConstructor
public final class PavelArchaic implements Script {
    private static final int SAFETY_DEVICE = 18917;
    private static final int PINCER_GOLEM = 22801;
    private static final int JACKHAMMER_GOLEM = 22804;
    private static final int[] INSIDE = {22802, 22802};
    private static final int CHANCE = 70;
    private static final int HEIGHT = 20;

    private final NpcAi ai;
    private final Spawns spawns;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(SAFETY_DEVICE, PINCER_GOLEM, JACKHAMMER_GOLEM).kill(this::breakOpen);
    }

    private void breakOpen(Kill kill) {
        if (ClockBridge.random().nextInt(100) >= CHANCE) {
            return;
        }
        final Npc broken = kill.npc();
        final Location above =
                new Location(broken.getX(), broken.getY(), broken.getZ() + HEIGHT, broken.getHeading());
        for (int golemId : INSIDE) {
            ai.attack(spawns.spawn(golemId, above), kill.player());
        }
    }
}
