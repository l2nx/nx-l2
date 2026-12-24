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
package app.l2nx.highfive.scripts.quests.baitchest;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course the quests for a chest caught with a special bait take. */
@Component
@RequiredArgsConstructor
public class BaitChestCourse {
    private static final int FIND_THE_CHEST = 1;
    private static final int DELIVER_THE_FIND = 2;

    private final Quests quests;
    private final Items items;

    public void register(ScriptRegistration on, BaitChest chest) {
        final QuestRegistration quest = quests.define(on, chest.questId()).items(chest.delivery());

        quest.start(chest.fisher())
                .requires(
                        player -> player.getLevel() >= chest.minLevel()
                                && quests.of(player, chest.baitQuest()).isCompleted(),
                        chest.refusalPage())
                .offer(chest.offerPage())
                .accept(chest.acceptPage());
        quest.talk(chest.fisher()).atStep(FIND_THE_CHEST).run(talk -> askForTheChest(talk, chest));
        quest.talk(chest.fisher()).atStep(DELIVER_THE_FIND).open(chest.deliveringPage());
        quest.talk(chest.receiver()).atStep(DELIVER_THE_FIND).open(chest.receiverPage());
        quest.link(chest.fisher(), chest.openLink()).atStep(FIND_THE_CHEST).run(click -> openTheChest(click, chest));
        quest.link(chest.receiver(), chest.deliverLink())
                .atStep(DELIVER_THE_FIND)
                .run(click -> deliver(click, chest));
    }

    private void askForTheChest(QuestTalk talk, BaitChest chest) {
        talk.open(items.has(talk.player(), chest.chest()) ? chest.chestPage() : chest.noChestPage());
    }

    private void openTheChest(QuestClick click, BaitChest chest) {
        if (!items.has(click.player(), chest.chest())) {
            click.open(chest.openLink());
            return;
        }

        items.give(click.player(), chest.delivery(), 1);
        items.takeAll(click.player(), chest.chest());
        click.progress().advanceTo(DELIVER_THE_FIND);
        click.open(chest.openedPage());
    }

    private void deliver(QuestClick click, BaitChest chest) {
        if (!items.has(click.player(), chest.delivery())) {
            click.open(chest.deliverLink());
            return;
        }

        items.give(click.player(), chest.reward(), 1);
        click.progress().finish();
        click.open(chest.deliveredPage());
    }
}
