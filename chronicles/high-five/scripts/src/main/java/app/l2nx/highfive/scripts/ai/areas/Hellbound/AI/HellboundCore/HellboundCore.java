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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.HellboundCore;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Up to the sixth level of Hellbound the Naia Failans feed its core with their beams.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class HellboundCore implements Script {
    private static final int CORE = 32331;
    private static final int NAIA_FAILAN = 18484;
    private static final SkillHolder BEAM = new SkillHolder(5493, 1);
    private static final int LAST_LEVEL_WITH_BEAMS = 6;
    private static final Duration BETWEEN_BEAMS = Duration.ofSeconds(10);
    private static final int REACH = 900;

    private final Casting casting;
    private final Hellbound hellbound;
    private final Neighbours neighbours;
    private final NpcAi ai;
    private final Timers timers;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(NAIA_FAILAN).spawn(naia -> ai.letWander(naia, false));
        on.npc(CORE).spawn(core -> timers.with(core).every(BETWEEN_BEAMS, () -> feed(core)));
    }

    private void feed(Npc core) {
        if (hellbound.level() > LAST_LEVEL_WITH_BEAMS) {
            return;
        }
        for (Npc naia : neighbours.of(core, REACH, NAIA_FAILAN)) {
            if (!naia.isChanneling()) {
                casting.castBeside(naia, core, BEAM);
            }
        }
    }
}
