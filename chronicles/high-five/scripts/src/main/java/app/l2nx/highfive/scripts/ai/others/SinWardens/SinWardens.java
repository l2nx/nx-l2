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
package app.l2nx.highfive.scripts.ai.others.SinWardens;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import lombok.RequiredArgsConstructor;

/**
 * A sin warden that has lost five of its slaves goes for new ones.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class SinWardens implements Script {
    private static final int[] SLAVES = {
        22424, 22425, 22426, 22427, 22428, 22429, 22430, 22432, 22433, 22434, 22435, 22436, 22437, 22438
    };
    private static final int SLAVES_IT_CAN_LOSE = 5;

    private final Death death;
    private final Spawns spawns;
    private final Speech speech;

    private final ScriptState<Losses> losses = ScriptState.of(Losses.class, Losses::new);

    private static final class Losses {
        private int slaves;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(SLAVES).kill(this::countTheLoss);
    }

    private void countTheLoss(Kill kill) {
        final Npc warden = spawns.leaderOf(kill.npc());
        if ((warden == null) || warden.isDead()) {
            return;
        }
        final Losses lost = losses.of(warden);
        lost.slaves++;
        if (lost.slaves == SLAVES_IT_CAN_LOSE) {
            speech.say(warden, NpcStringId.WE_MIGHT_NEED_NEW_SLAVES_I_LL_BE_BACK_SOON_SO_WAIT);
            death.kill(warden, kill.player());
        }
    }
}
