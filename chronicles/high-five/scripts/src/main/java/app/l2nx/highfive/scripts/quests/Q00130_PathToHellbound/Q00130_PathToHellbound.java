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
package app.l2nx.highfive.scripts.quests.Q00130_PathToHellbound;

import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Path To Hellbound (130)
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Q00130_PathToHellbound implements Script {
    // NPCs
    private static final int CASIAN = 30612;
    private static final int GALATE = 32292;

    // Item
    private static final int CASIANS_BLUE_CRYSTAL = 12823;

    // Steps
    private static final int FIND_GALATE = 1;
    private static final int ASK_FOR_A_PROOF = 2;
    private static final int BRING_THE_CRYSTAL = 3;

    // Misc
    private static final int MIN_LEVEL = 78;

    private final Quests quests;
    private final Items items;
    private final Hellbound hellbound;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 130).items(CASIANS_BLUE_CRYSTAL);

        quest.start(CASIAN)
                .requires(_ -> !hellbound.isLocked(), "30612-03.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30612-02.html")
                .offer("30612-01.htm")
                .pages("30612-04.htm")
                .accept("30612-05.html");
        quest.talk(CASIAN).atStep(FIND_GALATE).open("30612-06.html");
        quest.talk(CASIAN).atStep(ASK_FOR_A_PROOF).open("30612-07.html");
        quest.link(CASIAN, "30612-08.html").atStep(ASK_FOR_A_PROOF).run(click -> {
            click.progress().advanceTo(BRING_THE_CRYSTAL);
            items.give(click.player(), CASIANS_BLUE_CRYSTAL, 1);
            click.open("30612-08.html");
        });
        quest.talk(CASIAN).atStep(BRING_THE_CRYSTAL).open("30612-09.html");
        quest.giveAgain(items, CASIAN, CASIANS_BLUE_CRYSTAL, BRING_THE_CRYSTAL);

        quest.talk(GALATE).atStep(FIND_GALATE).open("32292-01.html");
        quest.link(GALATE, "32292-02.html").atStep(FIND_GALATE).open();
        quest.link(GALATE, "32292-03.html").atStep(FIND_GALATE).run(click -> {
            click.progress().advanceTo(ASK_FOR_A_PROOF);
            click.open("32292-03.html");
        });
        quest.talk(GALATE).atStep(ASK_FOR_A_PROOF).open("32292-04.html");
        quest.talk(GALATE).atStep(BRING_THE_CRYSTAL).open("32292-05.html");
        quest.link(GALATE, "32292-06.html").atStep(BRING_THE_CRYSTAL).open();
        quest.link(GALATE, "32292-07.html").atStep(BRING_THE_CRYSTAL).run(this::openTheWay);
    }

    private void openTheWay(QuestClick click) {
        if (items.has(click.player(), CASIANS_BLUE_CRYSTAL)) {
            click.progress().finish();
            click.open("32292-07.html");
        } else {
            click.openNothingHere();
        }
    }
}
