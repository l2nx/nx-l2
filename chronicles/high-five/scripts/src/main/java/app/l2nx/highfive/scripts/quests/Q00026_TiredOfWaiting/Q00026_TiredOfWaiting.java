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
package app.l2nx.highfive.scripts.quests.Q00026_TiredOfWaiting;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Tired Of Waiting (26)
 * @author corbin12
 */
@RequiredArgsConstructor
public final class Q00026_TiredOfWaiting implements Script {
    // NPCs
    private static final int ISAEL_SILVERSHADOW = 30655;
    private static final int KITZKA = 31045;

    // Items
    private static final int DELIVERY_BOX = 17281;
    private static final int LARGE_DRAGON_BONE = 17248;
    private static final int WILL_OF_ANTHARAS = 17266;
    private static final int SEALED_BLOOD_CRYSTAL = 17267;

    // Misc
    private static final int MIN_LEVEL = 80;

    private static final int DELIVER_THE_BOX = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 26).items(DELIVERY_BOX);

        quest.start(ISAEL_SILVERSHADOW)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30655-00.html")
                .offer("30655-01.htm")
                .pages("30655-02.htm", "30655-03.htm")
                .accept("30655-04.html", this::handOverTheBox);
        quest.talk(ISAEL_SILVERSHADOW).atStep(DELIVER_THE_BOX).open("30655-07.html");
        quest.talkAfterwards(ISAEL_SILVERSHADOW).open("30655-08.html");
        quest.link(ISAEL_SILVERSHADOW, "30655-05.html", "30655-06.html")
                .atStep(DELIVER_THE_BOX)
                .open();

        quest.talk(KITZKA).atStep(DELIVER_THE_BOX).run(this::receive);
        quest.link(
                        KITZKA,
                        "31045-02.html",
                        "31045-03.html",
                        "31045-05.html",
                        "31045-06.html",
                        "31045-07.html",
                        "31045-08.html",
                        "31045-09.html")
                .atStep(DELIVER_THE_BOX)
                .open();
        quest.link(KITZKA, "31045-04.html").atStep(DELIVER_THE_BOX).run(this::takeTheBox);
        quest.link(KITZKA, "31045-10.html")
                .atStep(DELIVER_THE_BOX)
                .run(click -> reward(click, LARGE_DRAGON_BONE, "31045-10.html"));
        quest.link(KITZKA, "31045-11.html")
                .atStep(DELIVER_THE_BOX)
                .run(click -> reward(click, WILL_OF_ANTHARAS, "31045-11.html"));
        quest.link(KITZKA, "31045-12.html")
                .atStep(DELIVER_THE_BOX)
                .run(click -> reward(click, SEALED_BLOOD_CRYSTAL, "31045-12.html"));
    }

    private void handOverTheBox(QuestClick click) {
        items.give(click.player(), DELIVERY_BOX, 1);
        click.open("30655-04.html");
    }

    private void receive(QuestTalk talk) {
        talk.open(items.has(talk.player(), DELIVERY_BOX) ? "31045-01.html" : "31045-09.html");
    }

    private void takeTheBox(QuestClick click) {
        items.takeAll(click.player(), DELIVERY_BOX);
        click.open("31045-04.html");
    }

    private void reward(QuestClick click, int itemId, String page) {
        items.give(click.player(), itemId, 1);
        click.progress().finish();
        click.open(page);
    }
}
