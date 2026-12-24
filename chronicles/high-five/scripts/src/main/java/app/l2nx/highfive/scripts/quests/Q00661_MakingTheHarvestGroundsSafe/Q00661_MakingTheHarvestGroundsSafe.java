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
package app.l2nx.highfive.scripts.quests.Q00661_MakingTheHarvestGroundsSafe;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Making the Harvest Grounds Safe (661)
 * @author Mobius
 */
@RequiredArgsConstructor
public final class Q00661_MakingTheHarvestGroundsSafe implements Script {
    // NPC
    private static final int NORMAN = 30210;

    // Items
    private static final int BIG_HORNET_STING = 8283;
    private static final int CLOUD_GEM = 8284;
    private static final int YOUNG_ARANEID_CLAW = 8285;

    // Monsters
    private static final int GIANT_POISON_BEE = 21095;
    private static final int CLOUDY_BEAST = 21096;
    private static final int YOUNG_ARANEID = 21097;

    // Misc
    private static final int MIN_LEVEL = 21;
    private static final int TROPHIES_FOR_BONUS = 10;
    private static final int BONUS = 5773;
    private static final int NO_LIMIT = 0;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 661).items(BIG_HORNET_STING, CLOUD_GEM, YOUNG_ARANEID_CLAW);

        quest.start(NORMAN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30210-02.htm")
                .offer("30210-01.htm")
                .accept("30210-03.htm");
        quest.talk(NORMAN).atAnyStep().run(this::showProgress);
        quest.link(NORMAN, "30210-08.html").atAnyStep().run(this::sellTrophies);
        quest.link(NORMAN, "30210-06.html").atAnyStep().open();
        quest.link(NORMAN, "30210-09.html").atAnyStep().run(this::leave);

        quest.kill(GIANT_POISON_BEE).atAnyStep().byRandomMember().run(kill -> collect(kill, BIG_HORNET_STING, 0.508));
        quest.kill(CLOUDY_BEAST).atAnyStep().byRandomMember().run(kill -> collect(kill, CLOUD_GEM, 0.5));
        quest.kill(YOUNG_ARANEID).atAnyStep().byRandomMember().run(kill -> collect(kill, YOUNG_ARANEID_CLAW, 0.516));
    }

    private void collect(QuestKill kill, int item, double chance) {
        items.collect(kill.player(), kill.npc(), item, 1, NO_LIMIT, chance);
    }

    private void showProgress(QuestTalk talk) {
        final boolean hasTrophies = items.has(talk.player(), BIG_HORNET_STING)
                || items.has(talk.player(), CLOUD_GEM)
                || items.has(talk.player(), YOUNG_ARANEID_CLAW);
        talk.open(hasTrophies ? "30210-04.html" : "30210-05.html");
    }

    private void sellTrophies(QuestClick click) {
        final long stings = items.count(click.player(), BIG_HORNET_STING);
        final long gems = items.count(click.player(), CLOUD_GEM);
        final long claws = items.count(click.player(), YOUNG_ARANEID_CLAW);
        long reward = (57 * stings) + (56 * gems) + (60 * claws);
        if ((stings + gems + claws) >= TROPHIES_FOR_BONUS) {
            reward += BONUS;
        }

        items.takeAll(click.player(), BIG_HORNET_STING, CLOUD_GEM, YOUNG_ARANEID_CLAW);
        items.rewardAdena(click.player(), reward);
        click.open("30210-08.html");
    }

    private void leave(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("30210-09.html");
    }
}
