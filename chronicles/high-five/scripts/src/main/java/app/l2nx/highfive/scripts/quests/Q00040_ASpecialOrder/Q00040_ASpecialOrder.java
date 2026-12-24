/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.quests.Q00040_ASpecialOrder;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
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
 * A Special Order (40)
 * @author Janiko
 */
@RequiredArgsConstructor
public final class Q00040_ASpecialOrder implements Script {
    // NPCs
    private static final int HELVETIA = 30081;
    private static final int OFULLE = 31572;
    private static final int GESTO = 30511;

    // Items
    private static final int ORANGE_SWIFT_FISH = 6450;
    private static final int ORANGE_UGLY_FISH = 6451;
    private static final int ORANGE_WIDE_FISH = 6452;
    private static final int GOLDEN_COBOL = 5079;
    private static final int BUR_COBOL = 5082;
    private static final int GREAT_COBOL = 5084;
    private static final int WONDROUS_CUBIC = 10632;
    private static final int BOX_OF_FISH = 12764;
    private static final int BOX_OF_SEED = 12765;

    private static final List<Integer> FISH = List.of(ORANGE_SWIFT_FISH, ORANGE_UGLY_FISH, ORANGE_WIDE_FISH);
    private static final List<Integer> COBOLS = List.of(GOLDEN_COBOL, BUR_COBOL, GREAT_COBOL);

    // Misc
    private static final int MIN_LEVEL = 40;
    private static final int FISH_OF_A_KIND = 10;
    private static final int COBOLS_OF_A_KIND = 40;

    private static final int TO_OFULLE = 2;
    private static final int GET_FISH = 3;
    private static final int BRING_FISH = 4;
    private static final int TO_GESTO = 5;
    private static final int GET_SEEDS = 6;
    private static final int BRING_SEEDS = 7;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 40).items(BOX_OF_FISH, BOX_OF_SEED);

        quest.start(HELVETIA)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30081-02.htm")
                .offer("30081-01.htm")
                .accept("accept", this::chooseTheOrder);
        quest.talk(HELVETIA).atStep(TO_OFULLE, GET_FISH).open("30081-05.html");
        quest.talk(HELVETIA).atStep(BRING_FISH).run(talk -> askForTheBox(talk, BOX_OF_FISH, "30081-06.html"));
        quest.talk(HELVETIA).atStep(TO_GESTO, GET_SEEDS).open("30081-08.html");
        quest.talk(HELVETIA).atStep(BRING_SEEDS).run(talk -> askForTheBox(talk, BOX_OF_SEED, "30081-09.html"));
        quest.link(HELVETIA, "30081-07.html")
                .atStep(BRING_FISH)
                .run(click -> reward(click, BOX_OF_FISH, "30081-07.html"));
        quest.link(HELVETIA, "30081-10.html")
                .atStep(BRING_SEEDS)
                .run(click -> reward(click, BOX_OF_SEED, "30081-10.html"));

        quest.talk(OFULLE).atStep(TO_OFULLE).open("31572-01.html");
        quest.talk(OFULLE).atStep(GET_FISH).run(this::packTheFish);
        quest.talk(OFULLE).atStep(BRING_FISH).open("31572-06.html");
        quest.giveAgain(items, OFULLE, BOX_OF_FISH, BRING_FISH);
        quest.link(OFULLE, "31572-02.html").atStep(TO_OFULLE).open();
        quest.link(OFULLE, "31572-03.html").atStep(TO_OFULLE).run(click -> agree(click, GET_FISH, "31572-03.html"));

        quest.talk(GESTO).atStep(TO_GESTO).open("30511-01.html");
        quest.talk(GESTO).atStep(GET_SEEDS).run(this::packTheSeeds);
        quest.talk(GESTO).atStep(BRING_SEEDS).open("30511-06.html");
        quest.giveAgain(items, GESTO, BOX_OF_SEED, BRING_SEEDS);
        quest.link(GESTO, "30511-02.html").atStep(TO_GESTO).open();
        quest.link(GESTO, "30511-03.html").atStep(TO_GESTO).run(click -> agree(click, GET_SEEDS, "30511-03.html"));
    }

    private void chooseTheOrder(QuestClick click) {
        final boolean fish = ClockBridge.random().nextBoolean();
        click.progress().advanceQuietlyTo(fish ? TO_OFULLE : TO_GESTO);
        click.open(fish ? "30081-03.html" : "30081-04.html");
    }

    private void agree(QuestClick click, int step, String page) {
        click.progress().advanceTo(step);
        click.open(page);
    }

    private void packTheFish(QuestTalk talk) {
        if (!takeEach(talk.player(), FISH, FISH_OF_A_KIND)) {
            talk.open("31572-04.html");
            return;
        }

        talk.progress().advanceTo(BRING_FISH);
        items.give(talk.player(), BOX_OF_FISH, 1);
        talk.open("31572-05.html");
    }

    private void packTheSeeds(QuestTalk talk) {
        if (!takeEach(talk.player(), COBOLS, COBOLS_OF_A_KIND)) {
            talk.open("30511-04.html");
            return;
        }

        talk.progress().advanceTo(BRING_SEEDS);
        items.give(talk.player(), BOX_OF_SEED, 1);
        talk.open("30511-05.html");
    }

    /** All of them or nothing. */
    private boolean takeEach(Player player, List<Integer> kinds, int count) {
        return items.take(
                player, kinds.stream().map(kind -> Items.item(kind, count)).toList());
    }

    private void askForTheBox(QuestTalk talk, int box, String page) {
        if (items.has(talk.player(), box)) {
            talk.open(page);
        } else {
            talk.openNothingHere();
        }
    }

    private void reward(QuestClick click, int box, String page) {
        if (!items.has(click.player(), box)) {
            return;
        }

        items.reward(click.player(), WONDROUS_CUBIC, 1);
        click.progress().finish();
        click.open(page);
    }
}
