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
package app.l2nx.highfive.scripts.ai.others.Remnants;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.world.combat.Death;
import lombok.RequiredArgsConstructor;

/**
 * The remnants of Hellbound die only of holy water, and only when next to nothing is left of them.
 *
 * @author DS
 */
@RequiredArgsConstructor
public final class Remnants implements Script {
    private static final int[] REMNANTS = {18463, 18464, 18465};
    private static final int HOLY_WATER = 2358;

    private final Death death;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(REMNANTS).spawn(death::survive).skillSeen(this::freeTheSoul);
    }

    private void freeTheSoul(SkillSeen seen) {
        final Npc remnant = seen.npc();
        if ((seen.skill().getId() == HOLY_WATER)
                && !remnant.isDead()
                && !seen.targets().isEmpty()
                && (seen.targets().getFirst() == remnant)
                && (remnant.getCurrentHp() < (remnant.getMaxHp() * 0.02))) {
            death.kill(remnant, seen.caster());
        }
    }
}
