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
package app.l2nx.highfive.scripts.ai.areas.DenOfEvil.RagnaOrcs;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.spawn.Spawns;
import lombok.RequiredArgsConstructor;

/**
 * @author Zealar, Mobius
 */
@RequiredArgsConstructor
public final class RagnaOrcHero implements Script {
    private static final int RAGNA_ORC_HERO = 22693;
    private static final int CHANCE_OF_THE_FIRST = 70;

    private final Spawns spawns;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(RAGNA_ORC_HERO)
                .spawn(hero -> spawns.spawnMinions(
                        hero, ClockBridge.random().nextInt(100) < CHANCE_OF_THE_FIRST ? "Privates1" : "Privates2"));
    }
}
