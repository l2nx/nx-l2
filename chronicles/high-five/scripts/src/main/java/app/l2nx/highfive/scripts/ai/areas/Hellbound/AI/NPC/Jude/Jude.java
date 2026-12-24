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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.NPC.Jude;

import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import lombok.RequiredArgsConstructor;

/**
 * Jude gives a ring for the treasure of the natives while the island is at its third level.
 *
 * @author DS
 */
@RequiredArgsConstructor
public final class Jude implements Script {
    private static final int JUDE = 32356;
    private static final int NATIVE_TREASURE = 9684;
    private static final int PRICE = 40;
    private static final int RING_OF_WIND_MASTERY = 9677;

    private final Items items;
    private final Hellbound hellbound;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(JUDE).firstTalk(this::greet).link("TreasureSacks", this::takeTheTreasure);
    }

    private void greet(Talk talk) {
        talk.open(
                switch (hellbound.level()) {
                    case 0, 1, 2 -> "32356-01.htm";
                    case 3, 4 -> "32356-01c.htm";
                    case 5 -> "32356-01a.htm";
                    default -> "32356-01b.htm";
                });
    }

    private void takeTheTreasure(Click click) {
        final Exchanged outcome = hellbound.level() == 3
                ? items.exchange(
                        click.player(), Items.item(NATIVE_TREASURE, PRICE), Items.item(RING_OF_WIND_MASTERY, 1))
                : Exchanged.NOT_ENOUGH;
        if (outcome != Exchanged.REFUSED) {
            click.open(outcome.isDone() ? "32356-02.htm" : "32356-02a.htm");
        }
    }
}
