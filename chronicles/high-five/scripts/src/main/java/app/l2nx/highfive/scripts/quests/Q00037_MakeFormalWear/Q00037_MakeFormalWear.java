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
package app.l2nx.highfive.scripts.quests.Q00037_MakeFormalWear;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Make Formal Wear (37)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00037_MakeFormalWear implements Script {
    // NPCs
    private static final int ALEXIS = 30842;
    private static final int LEIKAR = 31520;
    private static final int JEREMY = 31521;
    private static final int MIST = 31627;

    // Items
    private static final int FORMAL_WEAR = 6408;
    private static final int MYSTERIOUS_CLOTH = 7076;
    private static final int JEWEL_BOX = 7077;
    private static final int SEWING_KIT = 7078;
    private static final int DRESS_SHOES_BOX = 7113;
    private static final int BOX_OF_COOKIES = 7159;
    private static final int ICE_WINE = 7160;
    private static final int SIGNET_RING = 7164;

    // Misc
    private static final int MIN_LEVEL = 60;

    private static final int FIND_LEIKAR = 1;
    private static final int VISIT_JEREMY = 2;
    private static final int DELIVER_THE_WINE = 3;
    private static final int RETURN_TO_JEREMY = 4;
    private static final int DELIVER_THE_COOKIES = 5;
    private static final int BRING_THE_MATERIALS = 6;
    private static final int BRING_THE_SHOES = 7;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 37).items(SIGNET_RING, ICE_WINE, BOX_OF_COOKIES);

        quest.start(ALEXIS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30842-02.html")
                .offer("30842-01.htm")
                .accept("30842-03.htm");
        quest.talk(ALEXIS).atStep(FIND_LEIKAR).open("30842-04.html");

        quest.talk(LEIKAR).atStep(FIND_LEIKAR).open("31520-01.html");
        quest.talk(LEIKAR).atStep(VISIT_JEREMY).open("31520-03.html");
        quest.talk(LEIKAR).atStep(DELIVER_THE_COOKIES).open("31520-04.html");
        quest.talk(LEIKAR).atStep(BRING_THE_MATERIALS).run(this::askForMaterials);
        quest.talk(LEIKAR).atStep(BRING_THE_SHOES).run(this::askForShoes);
        quest.link(LEIKAR, "31520-02.html").atStep(FIND_LEIKAR).run(this::takeTheRing);
        quest.link(LEIKAR, "31520-05.html").atStep(DELIVER_THE_COOKIES).run(this::handOverTheCookies);
        quest.link(LEIKAR, "31520-08.html").atStep(BRING_THE_MATERIALS).run(this::handOverTheMaterials);
        quest.link(LEIKAR, "31520-12.html").atStep(BRING_THE_SHOES).run(this::reward);

        quest.talk(JEREMY).atStep(VISIT_JEREMY).open("31521-01.html");
        quest.talk(JEREMY).atStep(DELIVER_THE_WINE).open("31521-03.html");
        quest.giveAgain(items, JEREMY, ICE_WINE, DELIVER_THE_WINE);
        quest.talk(JEREMY).atStep(RETURN_TO_JEREMY).open("31521-04.html");
        quest.talk(JEREMY).atStep(DELIVER_THE_COOKIES).open("31521-06.html");
        quest.giveAgain(items, JEREMY, BOX_OF_COOKIES, DELIVER_THE_COOKIES);
        quest.link(JEREMY, "31521-02.html").atStep(VISIT_JEREMY).run(this::takeTheWine);
        quest.link(JEREMY, "31521-05.html").atStep(RETURN_TO_JEREMY).run(this::takeTheCookies);

        quest.talk(MIST).atStep(DELIVER_THE_WINE).open("31627-01.html");
        quest.talk(MIST).atStep(RETURN_TO_JEREMY).open("31627-03.html");
        quest.link(MIST, "31627-02.html").atStep(DELIVER_THE_WINE).run(this::handOverTheWine);
    }

    private void askForMaterials(QuestTalk talk) {
        final boolean all = items.hasAll(talk.player(), SEWING_KIT, JEWEL_BOX, MYSTERIOUS_CLOTH);
        talk.open(all ? "31520-06.html" : "31520-07.html");
    }

    private void askForShoes(QuestTalk talk) {
        talk.open(items.has(talk.player(), DRESS_SHOES_BOX) ? "31520-10.html" : "31520-11.html");
    }

    private void takeTheRing(QuestClick click) {
        items.give(click.player(), SIGNET_RING, 1);
        click.progress().advanceTo(VISIT_JEREMY);
        click.open("31520-02.html");
    }

    private void takeTheWine(QuestClick click) {
        items.give(click.player(), ICE_WINE, 1);
        click.progress().advanceTo(DELIVER_THE_WINE);
        click.open("31521-02.html");
    }

    private void handOverTheWine(QuestClick click) {
        if (!items.take(click.player(), ICE_WINE, 1)) {
            click.openNothingHere();
            return;
        }

        click.progress().advanceTo(RETURN_TO_JEREMY);
        click.open("31627-02.html");
    }

    private void takeTheCookies(QuestClick click) {
        items.give(click.player(), BOX_OF_COOKIES, 1);
        click.progress().advanceTo(DELIVER_THE_COOKIES);
        click.open("31521-05.html");
    }

    private void handOverTheCookies(QuestClick click) {
        if (!items.take(click.player(), BOX_OF_COOKIES, 1)) {
            click.openNothingHere();
            return;
        }

        click.progress().advanceTo(BRING_THE_MATERIALS);
        click.open("31520-05.html");
    }

    private void handOverTheMaterials(QuestClick click) {
        final boolean taken = items.take(
                click.player(),
                List.of(Items.item(SEWING_KIT, 1), Items.item(JEWEL_BOX, 1), Items.item(MYSTERIOUS_CLOTH, 1)));
        if (!taken) {
            click.open("31520-09.html");
            return;
        }

        click.progress().advanceTo(BRING_THE_SHOES);
        click.open("31520-08.html");
    }

    private void reward(QuestClick click) {
        if (!items.take(click.player(), DRESS_SHOES_BOX, 1)) {
            click.open("31520-13.html");
            return;
        }

        items.give(click.player(), FORMAL_WEAR, 1);
        click.progress().finish();
        click.open("31520-12.html");
    }
}
