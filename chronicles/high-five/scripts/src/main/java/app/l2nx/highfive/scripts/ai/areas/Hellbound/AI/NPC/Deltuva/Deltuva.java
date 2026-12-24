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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.NPC.Deltuva;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00132_MatrasCuriosity.Q00132_MatrasCuriosity;
import app.l2nx.highfive.world.movement.Movements;
import lombok.RequiredArgsConstructor;

/**
 * Deltuva leads whoever knows the Steel Citadel already into it.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class Deltuva implements Script {
    private static final int DELTUVA = 32313;
    private static final Location STEEL_CITADEL = new Location(17934, 283189, -9701);

    private final Quests quests;
    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(DELTUVA).link("teleport", this::letIn);
    }

    private void letIn(Click click) {
        if (quests.of(click.player(), Q00132_MatrasCuriosity.class).isCompleted()) {
            movements.teleport(click.player(), STEEL_CITADEL);
        } else {
            click.open("32313-02.htm");
        }
    }
}
