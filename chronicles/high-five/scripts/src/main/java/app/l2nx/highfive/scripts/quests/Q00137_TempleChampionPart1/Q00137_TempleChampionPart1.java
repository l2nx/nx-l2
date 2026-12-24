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
package app.l2nx.highfive.scripts.quests.Q00137_TempleChampionPart1;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Temple Champion - 1 (137)
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q00137_TempleChampionPart1 implements Script {
    // NPCs
    private static final int SYLVAIN = 30070;
    private static final int[] MOBS = {
        20083, // Granite Golem
        20144, // Hangman Tree
        20199, // Amber Basilisk
        20200, // Strain
        20201, // Ghoul
        20202, // Dead Seeker
    };

    // Items
    private static final int FRAGMENT = 10340;
    private static final int EXECUTOR = 10334;
    private static final int MISSIONARY = 10339;
    private static final int FRAGMENTS_NEEDED = 30;

    // Misc
    private static final int MIN_LEVEL = 35;
    private static final int MAX_REWARD_LEVEL = 40;

    private static final int PASS_THE_TEST = 1;
    private static final int TRACE_THE_REPORT = 2;
    private static final int BRING_THE_REPORT = 3;

    private static final QuestCounter QUESTIONS_ANSWERED = QuestCounter.named("questionsAnswered");
    private static final QuestCounter REPORT_HANDED_IN = QuestCounter.named("reportHandedIn");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 137).items(FRAGMENT);

        quest.start(SYLVAIN)
                .requires(
                        player -> (player.getLevel() >= MIN_LEVEL) && items.hasAll(player, EXECUTOR, MISSIONARY),
                        "30070-00.html")
                .offer("30070-01.htm")
                .accept("30070-02.htm");

        registerTest(quest);

        // Also at the next step, for who has lost a piece on the way.
        quest.kill(MOBS).atStep(TRACE_THE_REPORT, BRING_THE_REPORT).byKiller().run(this::collectAFragment);
        quest.talk(SYLVAIN).atStep(TRACE_THE_REPORT).open("30070-08.html");

        quest.talk(SYLVAIN).atStep(BRING_THE_REPORT).run(this::handInTheReport);
        quest.link(
                        SYLVAIN,
                        "30070-10.html",
                        "30070-11.html",
                        "30070-12.html",
                        "30070-13.html",
                        "30070-14.html",
                        "30070-15.html")
                .atStep(BRING_THE_REPORT)
                .open();
        quest.link(SYLVAIN, "30070-16.html").atStep(BRING_THE_REPORT).run(this::reward);
    }

    private void registerTest(QuestRegistration quest) {
        quest.talk(SYLVAIN)
                .atStep(PASS_THE_TEST)
                .run(talk -> talk.open(
                        switch (talk.progress().get(QUESTIONS_ANSWERED)) {
                            case 1 -> "30070-05.html";
                            case 2 -> "30070-06.html";
                            default -> "30070-03.html";
                        }));
        quest.link(SYLVAIN, "30070-03.html", "30070-04.html", "30070-07.html")
                .atStep(PASS_THE_TEST)
                .open();
        quest.link(SYLVAIN, "30070-05.html").atStep(PASS_THE_TEST).run(click -> {
            click.progress().set(QUESTIONS_ANSWERED, 1);
            click.open("30070-05.html");
        });
        quest.link(SYLVAIN, "30070-06.html").atStep(PASS_THE_TEST).run(click -> {
            if (click.progress().get(QUESTIONS_ANSWERED) >= 1) {
                click.progress().set(QUESTIONS_ANSWERED, 2);
                click.open("30070-06.html");
            }
        });
        quest.link(SYLVAIN, "30070-08.html").atStep(PASS_THE_TEST).run(click -> {
            if (click.progress().get(QUESTIONS_ANSWERED) == 2) {
                click.progress().advanceTo(TRACE_THE_REPORT);
                click.open("30070-08.html");
            }
        });
    }

    private void collectAFragment(QuestKill kill) {
        if ((kill.progress().get(REPORT_HANDED_IN) == 0)
                && items.collect(kill.player(), kill.npc(), FRAGMENT, 1, FRAGMENTS_NEEDED)) {
            kill.progress().advanceQuietlyTo(BRING_THE_REPORT);
        }
    }

    private void handInTheReport(QuestTalk talk) {
        final Player player = talk.player();
        if (talk.progress().get(REPORT_HANDED_IN) == 1) {
            talk.open("30070-10.html");
        } else if (items.count(player, FRAGMENT) >= FRAGMENTS_NEEDED) {
            items.takeAll(player, FRAGMENT);
            talk.progress().set(REPORT_HANDED_IN, 1);
            talk.open("30070-09.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void reward(QuestClick click) {
        if (click.progress().get(REPORT_HANDED_IN) == 0) {
            return;
        }

        final Player player = click.player();
        if (items.hasAll(player, EXECUTOR, MISSIONARY)) {
            items.takeAll(player, EXECUTOR, MISSIONARY);
            items.rewardAdena(player, 69_146);
            if (player.getLevel() <= MAX_REWARD_LEVEL) {
                quests.rewardExperience(player, 219_975, 13_047);
            }
            click.progress().finish();
        }
        click.open("30070-16.html");
    }
}
