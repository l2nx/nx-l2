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
package app.l2nx.highfive.scripts.quests.delivery;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course the quests take that send the player from one NPC to another with a thing. */
@Component
@RequiredArgsConstructor
public class DeliveryCourse {
    private static final int MIN_LEVEL = 74;

    private static final int DELIVER = 1;

    private final Quests quests;
    private final Items items;

    public void register(ScriptRegistration on, Delivery delivery) {
        final QuestRegistration quest = quests.define(on, delivery.questId()).items(delivery.item());

        final int sender = delivery.sender();
        quest.start(sender)
                .requires(player -> player.getLevel() >= MIN_LEVEL, sender + "-01.html")
                .offer(sender + "-00.htm")
                .accept(sender + "-02.html", click -> handOver(click, delivery));
        quest.talk(sender).atStep(DELIVER).open(sender + "-02.html");

        final int receiver = delivery.receiver();
        quest.talk(receiver).atStep(DELIVER).open(receiver + "-00.html");
        quest.link(receiver, receiver + "-01.html").atStep(DELIVER).run(click -> reward(click, delivery));
    }

    private void handOver(QuestClick click, Delivery delivery) {
        items.give(click.player(), delivery.item(), 1);
        click.open(delivery.sender() + "-02.html");
    }

    private void reward(QuestClick click, Delivery delivery) {
        if (!items.has(click.player(), delivery.item())) {
            click.open(delivery.receiver() + "-02.html");
            return;
        }

        items.rewardAdena(click.player(), delivery.adena());
        quests.rewardExperience(click.player(), delivery.exp(), delivery.sp());
        click.progress().finish();
        click.open(delivery.receiver() + "-01.html");
    }
}
