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
package app.l2nx.highfive.scripts.ai.areas.FrozenLabyrinth.Rafforty;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Rafforty makes a blessed necklace of Freya of a plain one and a bottle of her soul.
 *
 * @author malyelfik, Gladicek
 */
@RequiredArgsConstructor
public final class Rafforty implements Script {
    private static final int RAFFORTY = 32020;
    private static final int NECKLACE = 16025;
    private static final int BLESSED_NECKLACE = 16026;
    private static final int BOTTLE = 16027;

    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(RAFFORTY)
                .firstTalk("32020.html")
                .pages("32020-03.html", "32020-06.html")
                .link("32020-01.html", click -> show(click, NECKLACE, "32020-01.html", "32020-02.html"))
                .link("32020-04.html", click -> show(click, NECKLACE, "32020-04.html", "32020-05.html"))
                .link("32020-07.html", this::bless);
    }

    private void show(Click click, int item, String page, String pageWithoutIt) {
        click.open(items.has(click.player(), item) ? page : pageWithoutIt);
    }

    private void bless(Click click) {
        final Exchanged outcome = items.exchange(
                click.player(),
                List.of(Items.item(NECKLACE, 1), Items.item(BOTTLE, 1)),
                List.of(Items.item(BLESSED_NECKLACE, 1)));
        if (outcome != Exchanged.REFUSED) {
            click.open(outcome.isDone() ? "32020-07.html" : "32020-08.html");
        }
    }
}
