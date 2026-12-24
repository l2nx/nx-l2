/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.quests.homesick;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course of the quests in which Galladucci sends a traveller on three errands before the way home. */
@Component
@RequiredArgsConstructor
public class HomesickCourse {
    private static final int GALLADUCCI = 30097;
    private static final int GENTLER = 30094;
    private static final int SANDRA = 30090;
    private static final int DUSTIN = 30116;

    private static final int MARK_OF_TRAVELER = 7570;
    private static final int GALLADUCCIS_ORDER_1 = 7563;
    private static final int GALLADUCCIS_ORDER_2 = 7564;
    private static final int GALLADUCCIS_ORDER_3 = 7565;
    private static final int PURIFIED_MAGIC_NECKLACE = 7566;
    private static final int GEMSTONE_POWDER = 7567;
    private static final int MAGIC_SWORD_HILT = 7568;

    private static final int MIN_LEVEL = 3;

    private static final int VISIT_GENTLER = 1;
    private static final int BRING_THE_SWORD_HILT = 2;
    private static final int VISIT_SANDRA = 3;
    private static final int BRING_THE_POWDER = 4;
    private static final int VISIT_DUSTIN = 5;
    private static final int BRING_THE_NECKLACE = 6;

    private final Quests quests;
    private final Items items;

    /**
     * One thing handed to an NPC for another.
     *
     * @param askPage asks for the thing, is shown only to who holds it
     * @param refusalPage answers the link of a player who no longer does
     */
    @Builder(toBuilder = true)
    private record Swap(int npc, int step, int taken, int given, String askPage, String donePage, String refusalPage) {}

    public void register(ScriptRegistration on, HomesickErrand errand) {
        final QuestRegistration quest = quests.define(on, errand.questId())
                .items(
                        GALLADUCCIS_ORDER_1,
                        GALLADUCCIS_ORDER_2,
                        GALLADUCCIS_ORDER_3,
                        PURIFIED_MAGIC_NECKLACE,
                        GEMSTONE_POWDER,
                        MAGIC_SWORD_HILT);

        quest.start(GALLADUCCI)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30097-03.html")
                .requires(
                        player -> quests.of(player, errand.firstTrip()).isCompleted()
                                && items.has(player, MARK_OF_TRAVELER),
                        "30097-02.html")
                .offer("30097-01.htm")
                .accept("30097-04.htm", this::begin);
        quest.talk(GALLADUCCI).atStep(VISIT_GENTLER).open("30097-05.html");
        quest.giveAgain(items, GALLADUCCI, GALLADUCCIS_ORDER_1, VISIT_GENTLER);
        quest.talk(GALLADUCCI).atStep(VISIT_SANDRA).open("30097-09.html");
        quest.talk(GALLADUCCI).atStep(VISIT_DUSTIN).open("30097-13.html");

        fetch(quest, GENTLER, VISIT_GENTLER, GALLADUCCIS_ORDER_1, MAGIC_SWORD_HILT);
        swap(
                quest,
                Swap.builder()
                        .npc(GALLADUCCI)
                        .step(BRING_THE_SWORD_HILT)
                        .taken(MAGIC_SWORD_HILT)
                        .given(GALLADUCCIS_ORDER_2)
                        .askPage("30097-06.html")
                        .donePage("30097-07.html")
                        .refusalPage("30097-08.html")
                        .build());
        fetch(quest, SANDRA, VISIT_SANDRA, GALLADUCCIS_ORDER_2, GEMSTONE_POWDER);
        swap(
                quest,
                Swap.builder()
                        .npc(GALLADUCCI)
                        .step(BRING_THE_POWDER)
                        .taken(GEMSTONE_POWDER)
                        .given(GALLADUCCIS_ORDER_3)
                        .askPage("30097-10.html")
                        .donePage("30097-11.html")
                        .refusalPage("30097-12.html")
                        .build());
        fetch(quest, DUSTIN, VISIT_DUSTIN, GALLADUCCIS_ORDER_3, PURIFIED_MAGIC_NECKLACE);

        quest.talk(GALLADUCCI)
                .atStep(BRING_THE_NECKLACE)
                .run(talk -> openIfHolds(talk, PURIFIED_MAGIC_NECKLACE, "30097-14.html"));
        quest.link(GALLADUCCI, "30097-15.html").atStep(BRING_THE_NECKLACE).run(click -> reward(click, errand));
    }

    /** An order of Galladucci brought to one of the three, who gives the goods for it. */
    private void fetch(QuestRegistration quest, int npc, int step, int order, int goods) {
        swap(
                quest,
                Swap.builder()
                        .npc(npc)
                        .step(step)
                        .taken(order)
                        .given(goods)
                        .askPage(npc + "-01.html")
                        .donePage(npc + "-02.html")
                        .refusalPage(npc + "-03.html")
                        .build());
        quest.talk(npc).atStep(step + 1).open(npc + "-04.html");
    }

    private void swap(QuestRegistration quest, Swap swap) {
        quest.talk(swap.npc()).atStep(swap.step()).run(talk -> openIfHolds(talk, swap.taken(), swap.askPage()));
        quest.link(swap.npc(), swap.donePage()).atStep(swap.step()).run(click -> handOver(click, swap));
        quest.giveAgain(items, swap.npc(), swap.given(), swap.step() + 1);
    }

    private void openIfHolds(QuestTalk talk, int item, String page) {
        if (items.has(talk.player(), item)) {
            talk.open(page);
        } else {
            talk.openNothingHere();
        }
    }

    private void begin(QuestClick click) {
        items.give(click.player(), GALLADUCCIS_ORDER_1, 1);
        click.open("30097-04.htm");
    }

    private void handOver(QuestClick click, Swap swap) {
        if (!items.take(click.player(), swap.taken(), 1)) {
            click.open(swap.refusalPage());
            return;
        }

        items.give(click.player(), swap.given(), 1);
        click.progress().advanceTo(swap.step() + 1);
        click.open(swap.donePage());
    }

    private void reward(QuestClick click, HomesickErrand errand) {
        if (!items.has(click.player(), PURIFIED_MAGIC_NECKLACE)) {
            click.open("30097-16.html");
            return;
        }

        items.give(click.player(), errand.scroll(), 1);
        click.progress().finish();
        click.open("30097-15.html");
    }
}
