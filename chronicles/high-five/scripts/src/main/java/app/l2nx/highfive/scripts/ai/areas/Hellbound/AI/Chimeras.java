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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI;

import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.scripts.ai.areas.Hellbound.HellboundEngine;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Chimeras AI.
 * @author DS
 */
public class Chimeras extends Script {
    // NPCs
    private static final int[] NPCS = {
        22349, // Chimera of Earth
        22350, // Chimera of Darkness
        22351, // Chimera of Wind
        22352, // Chimera of Fire
    };
    private static final int CELTUS = 22353;

    // Locations
    private static final Location[] LOCATIONS = {
        new Location(3678, 233418, -3319),
        new Location(2038, 237125, -3363),
        new Location(7222, 240617, -2033),
        new Location(9969, 235570, -1993)
    };

    // Skills
    private static final int BOTTLE = 2359; // Magic Bottle

    // Items
    private static final int DIM_LIFE_FORCE = 9680;
    private static final int LIFE_FORCE = 9681;
    private static final int CONTAINED_LIFE_FORCE = 9682;

    // Misc
    private static final int CONTAINED_LIFE_FORCE_AMOUNT = RatesConfig.RATE_DEATH_DROP_AMOUNT_MULTIPLIER > 1
            ? (int) RatesConfig.RATE_DEATH_DROP_AMOUNT_MULTIPLIER
            : 1; // Retail value is 1

    public Chimeras() {
        addSkillSeeId(NPCS);
        addSpawnId(CELTUS);
        addSkillSeeId(CELTUS);
    }

    @Override
    public void onSpawn(Npc npc) {
        if (HellboundEngine.getInstance().getLevel() == 7) // Have random spawn points only in 7 level
        {
            final Location loc = getRandomEntry(LOCATIONS);
            if (!npc.isInsideRadius2D(loc, 200)) {
                npc.getSpawn().setLocation(loc);
                WorldPartition.loop().schedule(new Teleport(npc, loc), 100, TimeUnit.MILLISECONDS);
            }
        }
    }

    @Override
    public void onSkillSee(Npc npc, Player caster, Skill skill, List<WorldObject> targets, boolean isSummon) {
        if (((skill.getId() == BOTTLE) && !npc.isDead()) //
                && ((!targets.isEmpty()) && (targets.get(0) == npc)) //
                && (npc.getCurrentHp() < (npc.getMaxHp() * 0.1))) {
            if (HellboundEngine.getInstance().getLevel() == 7) {
                HellboundEngine.getInstance().updateTrust(3, true);
            }

            npc.vitals().setDead(true);
            npc.abortCast();
            if (npc.getId() == CELTUS) {
                npc.dropItem(caster, CONTAINED_LIFE_FORCE, CONTAINED_LIFE_FORCE_AMOUNT);
            } else {
                if (getRandom(100) < 80) {
                    npc.dropItem(caster, DIM_LIFE_FORCE, 1);
                } else if (getRandom(100) < 80) {
                    npc.dropItem(caster, LIFE_FORCE, 1);
                }
            }

            npc.onDecay();
        }
    }

    private static class Teleport implements Runnable {
        private final Npc npc;
        private final Location loc;

        public Teleport(Npc npc, Location loc) {
            this.npc = npc;
            this.loc = loc;
        }

        @Override
        public void run() {
            npc.teleToLocation(loc, false);
        }
    }
}
