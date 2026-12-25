/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.quests;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.world.spawn.Spawns;

/**
 * The hideout where Jinia tells four quests, a run for each player. Q10283 brings her to the open world for some minutes too, and
 * whoever has left the hideout early may go on with her there: then there is no run.
 */
public final class JiniaHideout {
    private static final int SIRRA = 32762;
    private static final Location BESIDE_JINIA = new Location(-23905, -8790, -5384, 56238);

    private JiniaHideout() {}

    /** The talk is over: the player does not come back to this run. */
    public static void leave(Npc jinia, Player player) {
        final InstanceWorld run = InstanceManager.getInstance().getWorld(jinia);
        if (run != null) {
            run.removeAllowed(player);
        }
    }

    /** Once in each run, also in a new one after the player has left the run she came to. In the open world she would stay for good. */
    public static void bringSirra(Spawns spawns, Npc jinia, NpcStringId words) {
        final InstanceWorld run = InstanceManager.getInstance().getWorld(jinia);
        if ((run != null) && (run.getNpc(SIRRA) == null)) {
            final Npc sirra = spawns.spawn(SIRRA, BESIDE_JINIA, run.getInstanceId());
            sirra.say(ChatType.NPC_GENERAL, words);
        }
    }
}
