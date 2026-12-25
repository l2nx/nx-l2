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
package app.l2nx.highfive.scripts.quests.seeddefence;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course the quests take in which Tepios sends a player to defend a part of the Seed of Infinity. */
@Component
@RequiredArgsConstructor
public class SeedDefenceCourse {
    private static final int TEPIOS = 32603;
    private static final int NOBLE_ENHANCEMENT_STONE = 14052;
    private static final int MIN_LEVEL = 75;

    private static final int DEFEND = 1;

    /** Not 0 once the defence has held: HallOfErosionDefence and HeartInfinityDefence write it. */
    private static final QuestCounter DEFENCE_DONE = QuestCounter.named("defenceDone");

    private final Quests quests;
    private final Items items;
    private final SeedOfInfinity seedOfInfinity;

    public void register(ScriptRegistration on, SeedDefence defence) {
        final QuestRegistration quest = quests.define(on, defence.questId());

        quest.start(TEPIOS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32603-00.html")
                .requires(_ -> seedOfInfinity.stage() == defence.stage(), "32603-00a.html")
                .offer("32603-01.htm")
                .pages("32603-02.html")
                .accept("32603-03.html");
        quest.talk(TEPIOS).atStep(DEFEND).run(talk -> talk(talk, defence));
    }

    private void talk(QuestTalk talk, SeedDefence defence) {
        if (talk.progress().get(DEFENCE_DONE) == 0) {
            talk.open("32603-04.html");
            return;
        }

        pay(talk.player(), defence);
        talk.progress().finishRepeatable();
        talk.open("32603-05.html");
    }

    private void pay(Player player, SeedDefence defence) {
        final int stones = ClockBridge.random().nextInt(defence.fewestStones(), defence.mostStones() + 1);
        if (defence.atRewardRate()) {
            items.reward(player, NOBLE_ENHANCEMENT_STONE, stones);
        } else {
            items.give(player, NOBLE_ENHANCEMENT_STONE, stones);
        }
    }
}
