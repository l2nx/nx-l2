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
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.NPC.FortuneTelling;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * The mine of fortune sells a fortune for 1,000 adena.
 *
 * @author Nyaran
 */
@RequiredArgsConstructor
public final class FortuneTelling implements Script {
    private static final int MINE = 32616;
    private static final int PRICE = 1_001;
    // Lines of the text files of the client.
    private static final int FIRST_FORTUNE = 1_800_309;
    private static final int LAST_FORTUNE = 1_800_695;

    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(MINE).talk(this::tell);
    }

    private void tell(Talk talk) {
        if (!items.take(talk.player(), Inventory.ADENA_ID, PRICE)) {
            talk.open("lowadena.htm");
            return;
        }
        final int fortune = ClockBridge.random().nextInt(FIRST_FORTUNE, LAST_FORTUNE + 1);
        talk.open("fortune.htm", Map.of("fortune", Integer.toString(fortune)));
    }
}
