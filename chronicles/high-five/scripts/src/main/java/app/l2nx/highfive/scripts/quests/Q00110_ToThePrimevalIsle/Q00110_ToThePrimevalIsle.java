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
package app.l2nx.highfive.scripts.quests.Q00110_ToThePrimevalIsle;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * To the Primeval Isle (110)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00110_ToThePrimevalIsle implements Script {
    // NPCs
    private static final int ANTON = 31338;
    private static final int MARQUEZ = 32113;

    // Item
    private static final int ANCIENT_BOOK = 8777;

    // Misc
    private static final int MIN_LEVEL = 75;

    private static final int DELIVER_THE_BOOK = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 110).items(ANCIENT_BOOK);

        quest.start(ANTON)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31338-0a.htm")
                .offer("31338-0b.htm")
                .pages("31338-0c.htm", "31338-0d.htm")
                .accept("31338-1.html", this::handOverTheBook);
        quest.talk(ANTON).atStep(DELIVER_THE_BOOK).open("31338-1a.html");

        quest.talk(MARQUEZ).atStep(DELIVER_THE_BOOK).open("32113-1.html");
        quest.link(MARQUEZ, "32113-1a.html", "32113-1b.html")
                .atStep(DELIVER_THE_BOOK)
                .open();
        for (String page : List.of("32113-2.html", "32113-2a.html")) {
            quest.link(MARQUEZ, page).atStep(DELIVER_THE_BOOK).run(click -> reward(click, page));
        }
    }

    private void handOverTheBook(QuestClick click) {
        items.give(click.player(), ANCIENT_BOOK, 1);
        click.open("31338-1.html");
    }

    private void reward(QuestClick click, String page) {
        items.rewardAdena(click.player(), 191678);
        quests.rewardExperience(click.player(), 251602, 25245);
        click.progress().finish();
        click.open(page);
    }
}
