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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.NPC.Kanaf;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;

/**
 * Kanaf tells one of three things about the city, whichever comes to his mind.
 *
 * @author GKR
 */
public final class Kanaf implements Script {
    private static final int KANAF = 32346;
    private static final List<String> STORIES = List.of("32346-01.htm", "32346-03.htm", "32346-02.htm");

    @Override
    public void register(ScriptRegistration on) {
        on.npc(KANAF)
                .firstTalk("32346.html")
                .link(
                        "info",
                        click -> click.open(STORIES.get(ClockBridge.random().nextInt(STORIES.size()))));
    }
}
