/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.ai.others.DustRider;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.util.LocationUtil;

/**
 * Dust Rider AI.
 * @author Zoey76
 * @since 2.6.0.0
 */
public class DustRider extends Script {
    private static final int DUST_RIDER = 25719;

    // Skills
    private static final SkillHolder NPC_HASTE_LEVEL_3 = new SkillHolder(6914, 3);

    // Variables
    private static final String CAST_FLAG = "CAST_FLAG";

    // Misc
    private static final int MAX_CHASE_DIST = 2500;
    private static final double MIN_HP_PERCENTAGE = 0.30;

    public DustRider() {
        addAttackId(DUST_RIDER);
    }

    @Override
    public void onAttack(Npc npc, Player attacker, int damage, boolean isSummon) {
        if (npc.isDead()) {
            return;
        }

        if (LocationUtil.calculateDistance(npc, npc.getSpawn(), false, false) > MAX_CHASE_DIST) {
            npc.teleToLocation(
                    npc.getSpawn().getX(), npc.getSpawn().getY(), npc.getSpawn().getZ());
        }

        if (!npc.getVariables().getBoolean(CAST_FLAG, false)
                && (npc.getCurrentHp() < (npc.getMaxHp() * MIN_HP_PERCENTAGE))) {
            npc.getVariables().set(CAST_FLAG, true);
            addSkillCastDesire(npc, npc, NPC_HASTE_LEVEL_3, 99999);
        }
    }

    public static void main(String[] args) {
        new DustRider();
    }
}
