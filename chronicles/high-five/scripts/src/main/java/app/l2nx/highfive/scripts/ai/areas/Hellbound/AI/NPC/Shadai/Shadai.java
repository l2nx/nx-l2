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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.NPC.Shadai;

import app.l2nx.highfive.clock.GameTime;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * @author GKR
 */
@RequiredArgsConstructor
public final class Shadai implements Script {
    private static final int SHADAI = 32347;
    private static final Location PLACE_BY_DAY = new Location(16882, 238952, 9776);
    private static final Location PLACE_BY_NIGHT = new Location(9064, 253037, -1928);
    private static final Duration BETWEEN_LOOKS = Duration.ofMinutes(1);

    private final Movements movements;
    private final Spawns spawns;
    private final Timers timers;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(SHADAI).spawn(shadai -> timers.with(shadai).every(BETWEEN_LOOKS, () -> followTheHour(shadai)));
    }

    private void followTheHour(Npc shadai) {
        final Location place = GameTime.isNight() ? PLACE_BY_NIGHT : PLACE_BY_DAY;
        if (shadai.getX() != place.getX()) {
            spawns.moveSpawnPoint(shadai, place);
            movements.teleport(shadai, place);
        }
    }
}
