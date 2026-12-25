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
package app.l2nx.highfive.scripts.ai.areas.FrozenLabyrinth;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import lombok.RequiredArgsConstructor;

/**
 * Two beasts of the Frozen Labyrinth that fall apart into six spirits when a skill of a warrior hits them.
 *
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class FrozenLabyrinth implements Script {
    private static final int PRONGHORN_SPIRIT = 22087;
    private static final int PRONGHORN = 22088;
    private static final int LOST_BUFFALO = 22093;
    private static final int FROST_BUFFALO = 22094;
    private static final int STEP = 20;

    private final NpcAi ai;
    private final Spawns spawns;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(PRONGHORN).attack(attack -> fallApart(attack, PRONGHORN_SPIRIT));
        on.npc(FROST_BUFFALO).attack(attack -> fallApart(attack, LOST_BUFFALO));
    }

    private void fallApart(Attack attack, int spirit) {
        final Npc beast = attack.npc();
        if (beast.isDecayed() || (attack.skill() == null) || attack.skill().isMagic()) {
            return;
        }
        for (int i = 0; i < 3; i++) {
            bring(spirit, attack, i * STEP, 0);
        }
        for (int i = 1; i <= 3; i++) {
            bring(spirit, attack, 0, i * STEP);
        }
        spawns.despawn(beast);
    }

    private void bring(int spirit, Attack attack, int alongX, int alongY) {
        final Npc beast = attack.npc();
        final Location place =
                new Location(beast.getX() + alongX, beast.getY() + alongY, beast.getZ(), beast.getHeading());
        ai.attack(spawns.spawn(spirit, place, beast.getInstanceId()), attack.player());
    }
}
