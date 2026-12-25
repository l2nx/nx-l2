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
package app.l2nx.highfive.scripts.quests.Q00603_DaimonTheWhiteEyedPart1;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Daimon the White-Eyed - Part 1 (603)
 * @author Mobius
 */
@RequiredArgsConstructor
public final class Q00603_DaimonTheWhiteEyedPart1 implements Script {
    // NPCs
    private static final int EYE_OF_ARGOS = 31683;
    /** The stone tablets; 1 once the player has read this one. */
    private static final Map<Integer, QuestCounter> TABLETS = Map.of(
            31548, QuestCounter.named("firstTabletRead"),
            31549, QuestCounter.named("secondTabletRead"),
            31550, QuestCounter.named("thirdTabletRead"),
            31551, QuestCounter.named("fourthTabletRead"),
            31552, QuestCounter.named("fifthTabletRead"));

    // Items
    private static final int SPIRIT_OF_DARKNESS = 7190;
    private static final int BROKEN_CRYSTAL = 7191;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_SPIRIT = Map.of(
            21297, 0.5, // Canyon Bandersnatch Slave
            21299, 0.519, // Buffalo Slave
            21304, 0.673); // Grendel Slave

    // Reward
    private static final int UNFINISHED_CRYSTAL = 7192;

    // Misc
    private static final int MIN_LEVEL = 73;
    private static final int SPIRITS_NEEDED = 200;

    private static final int READ_THE_FIRST_TABLET = 1;
    private static final int READ_THE_SECOND_TABLET = 2;
    private static final int READ_THE_THIRD_TABLET = 3;
    private static final int READ_THE_FOURTH_TABLET = 4;
    private static final int READ_THE_FIFTH_TABLET = 5;
    private static final int TELL_OF_THE_TABLETS = 6;
    private static final int COLLECT_SPIRITS = 7;
    private static final int BRING_THE_SPIRITS = 8;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 603).items(SPIRIT_OF_DARKNESS, BROKEN_CRYSTAL);

        quest.start(EYE_OF_ARGOS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31683-02.html")
                .offer("31683-01.htm")
                .accept("31683-03.htm");
        quest.talk(EYE_OF_ARGOS)
                .atStep(
                        READ_THE_FIRST_TABLET,
                        READ_THE_SECOND_TABLET,
                        READ_THE_THIRD_TABLET,
                        READ_THE_FOURTH_TABLET,
                        READ_THE_FIFTH_TABLET)
                .open("31683-04.html");
        TABLETS.forEach((tablet, read) -> registerTablet(quest, tablet, read));

        quest.talk(EYE_OF_ARGOS).atStep(TELL_OF_THE_TABLETS).open("31683-05.html");
        quest.link(EYE_OF_ARGOS, "31683-06.html").atStep(TELL_OF_THE_TABLETS).run(this::handOverTheCrystals);
        quest.talk(EYE_OF_ARGOS).atStep(COLLECT_SPIRITS).open("31683-07.html");
        quest.talk(EYE_OF_ARGOS).atStep(BRING_THE_SPIRITS).open("31683-08.html");
        quest.link(EYE_OF_ARGOS, "31683-10.html").atStep(BRING_THE_SPIRITS).run(this::reward);

        CHANCES_OF_A_SPIRIT.forEach((monster, chance) -> quest.kill(monster)
                .atStep(COLLECT_SPIRITS, BRING_THE_SPIRITS)
                .byRandomMember(player -> items.count(player, SPIRIT_OF_DARKNESS) < SPIRITS_NEEDED)
                .run(kill -> collect(kill, chance)));
    }

    private void registerTablet(QuestRegistration quest, int tablet, QuestCounter read) {
        quest.talk(tablet)
                .atStep(
                        READ_THE_FIRST_TABLET,
                        READ_THE_SECOND_TABLET,
                        READ_THE_THIRD_TABLET,
                        READ_THE_FOURTH_TABLET,
                        READ_THE_FIFTH_TABLET)
                .run(talk -> talk.open(tablet + (talk.progress().get(read) == 0 ? "-01.html" : "-03.html")));
        quest.talk(tablet)
                .atStep(TELL_OF_THE_TABLETS, COLLECT_SPIRITS, BRING_THE_SPIRITS)
                .open(tablet + "-03.html");
        quest.link(tablet, tablet + "-02.html")
                .atStep(
                        READ_THE_FIRST_TABLET,
                        READ_THE_SECOND_TABLET,
                        READ_THE_THIRD_TABLET,
                        READ_THE_FOURTH_TABLET,
                        READ_THE_FIFTH_TABLET)
                .run(click -> read(click, tablet, read));
    }

    private void read(QuestClick click, int tablet, QuestCounter read) {
        final QuestProgress progress = click.progress();
        if (progress.get(read) != 0) {
            click.open(tablet + "-03.html");
            return;
        }

        progress.set(read, 1);
        items.give(click.player(), BROKEN_CRYSTAL, 1);
        int step = READ_THE_FIRST_TABLET;
        while (!progress.isAtStep(step)) {
            step++;
        }
        progress.advanceTo(step + 1);
        click.open(tablet + "-02.html");
    }

    /** The step proves that all tablets are read: a crystal that was lost is not asked for. */
    private void handOverTheCrystals(QuestClick click) {
        items.takeAll(click.player(), BROKEN_CRYSTAL);
        click.progress().advanceTo(COLLECT_SPIRITS);
        click.open("31683-06.html");
    }

    private void collect(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), SPIRIT_OF_DARKNESS, 1, SPIRITS_NEEDED, chance)) {
            kill.progress().advanceQuietlyTo(BRING_THE_SPIRITS);
        }
    }

    private void reward(QuestClick click) {
        if (items.count(click.player(), SPIRIT_OF_DARKNESS) < SPIRITS_NEEDED) {
            click.open("31683-11.html");
            return;
        }

        items.give(click.player(), UNFINISHED_CRYSTAL, 1);
        click.progress().finishRepeatable();
        click.open("31683-10.html");
    }
}
