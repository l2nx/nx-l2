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
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import lombok.RequiredArgsConstructor;

/**
 * A raid of Dragon Valley. It hurries once its health is low.
 *
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class DustRider implements Script {
    private static final int DUST_RIDER = 25719;
    private static final SkillHolder NPC_HASTE = new SkillHolder(6914, 3);
    private static final int LEASH = 2500;
    private static final int EAGER = 99999;

    private final NpcAi ai;
    private final Movements movements;

    private final ScriptState<Fight> fights = ScriptState.of(Fight.class, Fight::new);

    private static final class Fight {
        private boolean hurried;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(DUST_RIDER).attack(this::struck);
    }

    private void struck(Attack attack) {
        final Npc rider = attack.npc();
        if (rider.isDead()) {
            return;
        }
        movements.fetchHome(rider, LEASH);
        final Fight fight = fights.of(rider);
        if (!fight.hurried && (rider.getCurrentHp() < (rider.getMaxHp() * 0.5))) {
            fight.hurried = true;
            ai.cast(rider, rider, NPC_HASTE, EAGER);
        }
    }
}
