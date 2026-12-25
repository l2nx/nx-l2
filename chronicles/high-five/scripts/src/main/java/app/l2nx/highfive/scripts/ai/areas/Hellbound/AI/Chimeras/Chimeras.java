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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Chimeras;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * The chimeras of Hellbound: whoever opens a Magic Bottle before a dying one gets its life force instead of a kill.
 *
 * @author DS
 */
@RequiredArgsConstructor
public final class Chimeras implements Script {
    private static final int[] CHIMERAS = {22349, 22350, 22351, 22352};
    private static final int CELTUS = 22353;
    private static final int MAGIC_BOTTLE = 2359;
    private static final int DIM_LIFE_FORCE = 9680;
    private static final int LIFE_FORCE = 9681;
    private static final int CONTAINED_LIFE_FORCE = 9682;
    private static final int CHANCE_OF_A_FORCE = 80;
    private static final int LEVEL_OF_LIFE_FORCE = 7;
    private static final int TRUST_FOR_A_CHIMERA = 3;
    private static final int THERE_ALREADY = 200;
    private static final List<Location> PLACES_OF_CELTUS = List.of(
            new Location(3678, 233418, -3319),
            new Location(2038, 237125, -3363),
            new Location(7222, 240617, -2033),
            new Location(9969, 235570, -1993));

    private final Hellbound hellbound;
    private final Drops drops;
    private final Movements movements;
    private final Spawns spawns;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(CHIMERAS).skillSeen(seen -> {
            if (isCaught(seen)) {
                dropAForce(seen);
                carryAway(seen.npc());
            }
        });
        on.npc(CELTUS).spawn(this::goSomewhereElse).skillSeen(seen -> {
            if (isCaught(seen)) {
                drops.drop(seen.npc(), seen.caster(), CONTAINED_LIFE_FORCE, Math.max(1, (int)
                        GameSettings.RATES.get().drop().amount().monster()));
                carryAway(seen.npc());
            }
        });
    }

    private void goSomewhereElse(Npc celtus) {
        if (hellbound.level() != LEVEL_OF_LIFE_FORCE) {
            return;
        }
        final Location place = PLACES_OF_CELTUS.get(ClockBridge.random().nextInt(PLACES_OF_CELTUS.size()));
        if (!celtus.isInsideRadius2D(place, THERE_ALREADY)) {
            spawns.moveSpawnPoint(celtus, place);
            movements.teleport(celtus, place);
        }
    }

    private static boolean isCaught(SkillSeen seen) {
        final Npc chimera = seen.npc();
        return (seen.skill().getId() == MAGIC_BOTTLE)
                && !chimera.isDead()
                && seen.targets().contains(chimera)
                && (chimera.getCurrentHp() < (chimera.getMaxHp() * 0.1));
    }

    private void dropAForce(SkillSeen seen) {
        if (ClockBridge.random().nextInt(100) < CHANCE_OF_A_FORCE) {
            drops.drop(seen.npc(), seen.caster(), DIM_LIFE_FORCE, 1);
        } else if (ClockBridge.random().nextInt(100) < CHANCE_OF_A_FORCE) {
            drops.drop(seen.npc(), seen.caster(), LIFE_FORCE, 1);
        }
    }

    private void carryAway(Npc chimera) {
        if (hellbound.level() == LEVEL_OF_LIFE_FORCE) {
            hellbound.addTrust(TRUST_FOR_A_CHIMERA);
        }
        spawns.despawn(chimera);
    }
}
