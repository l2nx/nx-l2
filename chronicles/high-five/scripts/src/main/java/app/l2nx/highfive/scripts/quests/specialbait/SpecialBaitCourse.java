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
package app.l2nx.highfive.scripts.quests.specialbait;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** A fisherman makes lures from what the player collects from one kind of monster. */
@Component
@RequiredArgsConstructor
public class SpecialBaitCourse {
    private static final int INGREDIENTS = 100;
    private static final double CHANCE = 0.33;
    private static final int LURES = 4;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    public void register(ScriptRegistration on, SpecialBait bait) {
        final QuestRegistration quest = quests.define(on, bait.questId()).items(bait.ingredient());
        final int fisherman = bait.fisherman();

        quest.start(fisherman)
                .requires(player -> player.getLevel() >= bait.minLevel(), bait.tooLowPage())
                .offer(bait.offerPage())
                .accept(bait.acceptPage());
        quest.talk(fisherman).atStep(COLLECT).open(bait.collectPage());
        quest.talk(fisherman).atStep(RETURN).open(bait.returnPage());
        quest.link(fisherman, bait.handOverLink()).atStep(COLLECT, RETURN).run(click -> reward(click, bait));

        quest.kill(bait.monster()).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, bait));
    }

    private void collect(QuestKill kill, SpecialBait bait) {
        if (items.collect(kill.player(), kill.npc(), bait.ingredient(), 1, INGREDIENTS, CHANCE)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestClick click, SpecialBait bait) {
        if (!click.progress().isAtStep(RETURN) || (items.count(click.player(), bait.ingredient()) < INGREDIENTS)) {
            click.open(bait.notEnoughPage());
            return;
        }

        items.give(click.player(), bait.lure(), LURES);
        click.progress().finish();
        click.open(bait.rewardPage());
    }
}
