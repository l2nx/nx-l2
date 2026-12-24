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
package app.l2nx.highfive.scripts.quests.hotsprings;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course of the quests in which Jeremy sends the player around the Hot Springs. */
@Component
@RequiredArgsConstructor
public class HotSpringCourse {
    private static final int JEREMY = 31521;

    private static final int QUICK_STEP_POTION = 734;
    private static final int SEALED_RING_OF_AURAKYRA = 6849;
    private static final int SEALED_SANDDRAGONS_EARING = 6847;
    private static final int SEALED_DRAGON_NECKLACE = 6851;

    private static final int MIN_LEVEL = 68;
    private static final int ADENA = 18800;

    private static final int FIRST_CUSTOMER = 1;
    private static final int RETURN_TO_JEREMY = 6;
    private static final int SEE_THE_PAYER = 7;

    private final Quests quests;
    private final Items items;

    public void register(ScriptRegistration on, HotSpringRound round) {
        final QuestRegistration quest = quests.define(on, round.questId()).items(round.goods(), round.price());

        quest.start(JEREMY)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31521-02.htm")
                .offer("31521-01.htm")
                .accept("31521-03.htm", click -> {
                    items.give(click.player(), round.goods(), round.carriers().size());
                    click.open("31521-03.htm");
                });
        quest.talk(JEREMY).atStep(FIRST_CUSTOMER).open("31521-04.html");
        quest.talk(JEREMY).atStep(RETURN_TO_JEREMY).open("31521-05.html");
        quest.link(JEREMY, "31521-06.html").atStep(RETURN_TO_JEREMY).run(click -> collectWages(click, round));
        quest.talk(JEREMY).atStep(SEE_THE_PAYER).open("31521-08.html");

        int step = FIRST_CUSTOMER;
        for (int customer : round.carriers()) {
            final int next = step + 1;
            quest.talk(customer).atStep(step).open(customer + "-01.html");
            quest.link(customer, customer + "-02.html").atStep(step).run(click -> deliver(click, round, next));
            quest.talk(customer).atStep(next).open(customer + "-04.html");
            step = next;
        }

        quest.talk(round.payer()).atStep(SEE_THE_PAYER).open(round.payer() + "-01.html");
        quest.link(round.payer(), round.payer() + "-02.html")
                .atStep(SEE_THE_PAYER)
                .run(click -> pay(click, round));
    }

    private void deliver(QuestClick click, HotSpringRound round, int next) {
        if (!items.has(click.player(), round.goods())) {
            click.open(click.npc().getId() + "-03.html");
            return;
        }

        click.progress().advanceTo(next);
        items.take(click.player(), round.goods(), 1);
        items.give(click.player(), round.price(), 1);
        click.open(click.npc().getId() + "-02.html");
    }

    private void collectWages(QuestClick click, HotSpringRound round) {
        if (items.count(click.player(), round.price()) < round.carriers().size()) {
            click.open("31521-07.html");
            return;
        }

        click.progress().advanceTo(SEE_THE_PAYER);
        items.takeAll(click.player(), round.price());
        click.open("31521-06.html");
    }

    private void pay(QuestClick click, HotSpringRound round) {
        final int draw = ClockBridge.random().nextInt(1000);
        if (draw < 800) {
            items.reward(click.player(), QUICK_STEP_POTION, 1);
            items.rewardAdena(click.player(), ADENA);
        } else if (draw < 880) {
            items.reward(click.player(), SEALED_RING_OF_AURAKYRA, 1);
        } else if (draw < 960) {
            items.reward(click.player(), SEALED_SANDDRAGONS_EARING, 1);
        } else {
            items.reward(click.player(), SEALED_DRAGON_NECKLACE, 1);
        }

        click.progress().finishRepeatable();
        click.open(round.payer() + "-02.html");
    }
}
