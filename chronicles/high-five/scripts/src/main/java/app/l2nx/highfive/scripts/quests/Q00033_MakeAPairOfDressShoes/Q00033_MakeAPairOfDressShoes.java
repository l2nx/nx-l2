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
package app.l2nx.highfive.scripts.quests.Q00033_MakeAPairOfDressShoes;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Inventory;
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
 * Make a Pair of Dress Shoes (33)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00033_MakeAPairOfDressShoes implements Script {
    // NPCs
    private static final int IAN = 30164;
    private static final int WOODLEY = 30838;
    private static final int LEIKAR = 31520;

    // Items
    private static final int LEATHER = 1882;
    private static final int THREAD = 1868;
    private static final int DRESS_SHOES_BOX = 7113;

    // Misc
    private static final int MIN_LEVEL = 60;
    private static final int LEATHER_COUNT = 200;
    private static final int THREAD_COUNT = 600;
    /** What the player must have at once: Woodley's price and the debt paid to Ian. */
    private static final int WHOLE_PRICE = 500000;

    private static final int WOODLEYS_PRICE = 200000;
    private static final int DEBT_TO_IAN = 300000;

    private static final int MEET_LEIKAR = 1;
    private static final int MEET_WOODLEY = 2;
    private static final int GATHER_INGREDIENTS = 3;
    private static final int PAY_IAN = 4;
    private static final int RETURN_TO_WOODLEY = 5;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 33);

        quest.start(WOODLEY)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30838-02.html")
                .offer("30838-01.htm")
                .accept("30838-03.htm");
        quest.talk(WOODLEY).atStep(MEET_LEIKAR).open("30838-04.html");
        quest.talk(WOODLEY).atStep(MEET_WOODLEY).open("30838-05.html");
        quest.talk(WOODLEY).atStep(GATHER_INGREDIENTS).run(this::askForIngredients);
        quest.talk(WOODLEY).atStep(PAY_IAN).open("30838-11.html");
        quest.talk(WOODLEY).atStep(RETURN_TO_WOODLEY).open("30838-12.html");
        quest.link(WOODLEY, "30838-06.html").atStep(MEET_WOODLEY).run(this::agreeToGather);
        quest.link(WOODLEY, "30838-09.html").atStep(GATHER_INGREDIENTS).run(this::takeIngredients);
        quest.link(WOODLEY, "30838-13.html").atStep(RETURN_TO_WOODLEY).run(this::reward);

        quest.talk(LEIKAR).atStep(MEET_LEIKAR).open("31520-01.html");
        quest.talk(LEIKAR).atStep(MEET_WOODLEY).open("31520-03.html");
        quest.link(LEIKAR, "31520-02.html").atStep(MEET_LEIKAR).run(this::sendBackToWoodley);

        quest.talk(IAN).atStep(PAY_IAN).open("30164-01.html");
        quest.talk(IAN).atStep(RETURN_TO_WOODLEY).open("30164-04.html");
        quest.link(IAN, "30164-02.html").atStep(PAY_IAN).run(this::payTheDebt);
    }

    private void askForIngredients(QuestTalk talk) {
        final Player player = talk.player();
        final boolean enough = (items.count(player, LEATHER) >= LEATHER_COUNT)
                && (items.count(player, THREAD) >= THREAD_COUNT)
                && (player.getAdena() >= WHOLE_PRICE);
        talk.open(enough ? "30838-07.html" : "30838-08.html");
    }

    private void agreeToGather(QuestClick click) {
        click.progress().advanceTo(GATHER_INGREDIENTS);
        click.open("30838-06.html");
    }

    private void takeIngredients(QuestClick click) {
        final boolean taken = items.take(
                click.player(),
                List.of(
                        Items.item(LEATHER, LEATHER_COUNT),
                        Items.item(THREAD, THREAD_COUNT),
                        Items.adena(WOODLEYS_PRICE)));
        if (!taken) {
            click.open("30838-10.html");
            return;
        }

        click.progress().advanceTo(PAY_IAN);
        click.open("30838-09.html");
    }

    private void sendBackToWoodley(QuestClick click) {
        click.progress().advanceTo(MEET_WOODLEY);
        click.open("31520-02.html");
    }

    private void payTheDebt(QuestClick click) {
        if (!items.take(click.player(), Inventory.ADENA_ID, DEBT_TO_IAN)) {
            click.open("30164-03.html");
            return;
        }

        click.progress().advanceTo(RETURN_TO_WOODLEY);
        click.open("30164-02.html");
    }

    private void reward(QuestClick click) {
        items.give(click.player(), DRESS_SHOES_BOX, 1);
        click.progress().finish();
        click.open("30838-13.html");
    }
}
