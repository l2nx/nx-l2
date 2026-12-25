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
package app.l2nx.highfive.scripts.ai.others.Sandstorms;

import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.casting.Casting;
import lombok.RequiredArgsConstructor;

/**
 * A sandstorm of Hellbound throws back whoever comes near.
 *
 * @author Ectis
 */
@RequiredArgsConstructor
public final class Sandstorms implements Script {
    private static final int SANDSTORM = 32350;
    private static final SkillHolder GUST = new SkillHolder(5435, 1);

    private final Casting casting;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(SANDSTORM).aggroRange(approach -> casting.cast(approach.npc(), approach.player(), GUST));
    }
}
