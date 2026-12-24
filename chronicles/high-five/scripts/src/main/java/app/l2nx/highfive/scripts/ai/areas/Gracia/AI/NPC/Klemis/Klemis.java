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
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.NPC.Klemis;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.movement.Movements;
import lombok.RequiredArgsConstructor;

/**
 * Klemis lets the strong into the Seed of Annihilation.
 *
 * @author St3eT
 */
@RequiredArgsConstructor
public final class Klemis implements Script {
    private static final int KLEMIS = 32734;
    private static final int MIN_LEVEL = 80;
    private static final Location INSIDE = new Location(-180218, 185923, -10576);

    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(KLEMIS).firstTalk("32734.html").link("portInside", this::letIn);
    }

    private void letIn(Click click) {
        if (click.player().getLevel() >= MIN_LEVEL) {
            movements.teleport(click.player(), INSIDE);
        } else {
            click.open("32734-01.html");
        }
    }
}
