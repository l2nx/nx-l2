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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.NPC.Solomon;

import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import lombok.RequiredArgsConstructor;

/**
 * Solomon has his own words from the fifth level of the island on.
 *
 * @author DS
 */
@RequiredArgsConstructor
public final class Solomon implements Script {
    private static final int SOLOMON = 32355;

    private final Hellbound hellbound;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(SOLOMON).firstTalk(this::greet);
    }

    private void greet(Talk talk) {
        final int level = hellbound.level();
        if (level < 5) {
            talk.open("32355.htm");
        } else {
            talk.open(level <= 6 ? "32355-01.htm" : "32355-01a.htm");
        }
    }
}
