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
package app.l2nx.highfive.scripts.ai.others.Gordon;

import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.ai.NpcAi;
import lombok.RequiredArgsConstructor;

/**
 * Gordon hunts whoever holds a cursed weapon, however far that leads him.
 *
 * @author TOFIZ, malyelfik
 */
@RequiredArgsConstructor
public final class Gordon implements Script {
    private static final int GORDON = 29095;

    private final NpcAi ai;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(GORDON).spawn(ai::neverReturn).sees(sight -> {
            if ((sight.seen() instanceof Player player) && CursedHolders.isHolder(player)) {
                ai.attack(sight.npc(), player);
            }
        });
    }
}
