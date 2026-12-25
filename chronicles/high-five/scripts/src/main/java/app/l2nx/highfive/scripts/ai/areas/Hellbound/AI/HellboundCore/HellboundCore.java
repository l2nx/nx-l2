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

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;

/**
 * Manages Naia's cast on the Hellbound Core
 * @author GKR
 */
public class HellboundCore extends Script {
    private static final Hellbound HELLBOUND = new Hellbound();

    // NPCs
    private static final int NAIA = 18484;
    private static final int HELLBOUND_CORE = 32331;

    // Skills
    private static final SkillHolder BEAM = new SkillHolder(5493, 1);

    public HellboundCore() {
        addSpawnId(HELLBOUND_CORE, NAIA);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        if (event.equalsIgnoreCase("cast") && (HELLBOUND.level() <= 6)) {
            World.forEachVisibleObjectInRange(npc, Creature.class, 900, naia -> {
                if ((naia != null)
                        && naia.isMonster()
                        && (naia.getId() == NAIA)
                        && !naia.isDead()
                        && !naia.isChanneling()) {
                    naia.setTarget(npc);
                    naia.doSimultaneousCast(BEAM.getSkill());
                }
            });
            startQuestTimer("cast", 10000, npc, null);
        }

        return super.onEvent(event, npc, player);
    }

    @Override
    public void onSpawn(Npc npc) {
        if (npc.getId() == NAIA) {
            npc.setRandomWalking(false);
        } else {
            startQuestTimer("cast", 10000, npc, null);
        }
    }
}
