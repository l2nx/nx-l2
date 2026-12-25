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
package app.l2nx.highfive.scripts.quests.Q00107_MercilessPunishment;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import lombok.RequiredArgsConstructor;

/**
 * Merciless Punishment (107)
 * @author Janiko
 */
@RequiredArgsConstructor
public final class Q00107_MercilessPunishment implements Script {
    // NPCs
    private static final int URUTU_CHIEF_HATOS = 30568;
    private static final int CENTURION_PARUGON = 30580;

    // Items
    private static final int BUTCHER = 1510;
    private static final int LESSER_HEALING_POTION = 1060;
    private static final int HATOSS_ORDER_1 = 1553;
    private static final int HATOSS_ORDER_2 = 1554;
    private static final int HATOSS_ORDER_3 = 1555;
    private static final int LETTER_TO_DARK_ELF = 1556;
    private static final int LETTER_TO_HUMAN = 1557;
    private static final int LETTER_TO_ELF = 1558;
    private static final int SOULSHOTS_FOR_BEGINNERS = 5789;
    private static final int[] ECHO_CRYSTALS = {
        4412, // Theme of Battle
        4413, // Theme of Love
        4414, // Theme of Solitude
        4415, // Theme of Feast
        4416 // Theme of Celebration
    };

    // Monster
    private static final int BARANKA_MESSENGER = 27041;

    // Misc
    private static final int MIN_LEVEL = 10;
    private static final int ROOKIE_UNDER_LEVEL = 25;
    private static final int GIVE_UP_PAY = 200;
    private static final int GUIDE_ERRAND = 100000;

    private static final int MEET_PARUGON = 1;
    private static final int HUNT_THE_FIRST_LETTER = 2;
    private static final int BRING_THE_FIRST_LETTER = 3;
    private static final int HUNT_THE_SECOND_LETTER = 4;
    private static final int BRING_THE_SECOND_LETTER = 5;
    private static final int HUNT_THE_THIRD_LETTER = 6;
    private static final int BRING_THE_THIRD_LETTER = 7;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 107)
                .items(
                        HATOSS_ORDER_1,
                        HATOSS_ORDER_2,
                        HATOSS_ORDER_3,
                        LETTER_TO_DARK_ELF,
                        LETTER_TO_HUMAN,
                        LETTER_TO_ELF);

        quest.start(URUTU_CHIEF_HATOS)
                .requires(player -> player.getRace() == Race.ORC, "30568-01.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30568-02.htm")
                .offer("30568-03.htm")
                .accept("30568-04.htm", this::begin);
        quest.talk(URUTU_CHIEF_HATOS)
                .atStep(MEET_PARUGON, HUNT_THE_FIRST_LETTER)
                .open("30568-05.html");
        quest.talk(URUTU_CHIEF_HATOS)
                .atStep(BRING_THE_FIRST_LETTER)
                .run(talk -> show(talk, "30568-06.html", "30568-05.html", LETTER_TO_HUMAN));
        quest.talk(URUTU_CHIEF_HATOS).atStep(HUNT_THE_SECOND_LETTER).open("30568-08.html");
        quest.talk(URUTU_CHIEF_HATOS)
                .atStep(BRING_THE_SECOND_LETTER)
                .run(talk -> show(talk, "30568-09.html", "30568-08.html", LETTER_TO_HUMAN, LETTER_TO_DARK_ELF));
        quest.talk(URUTU_CHIEF_HATOS).atStep(HUNT_THE_THIRD_LETTER).open("30568-10.html");
        quest.talk(URUTU_CHIEF_HATOS).atStep(BRING_THE_THIRD_LETTER).run(this::reward);
        quest.link(URUTU_CHIEF_HATOS, "30568-07.html")
                .atStep(BRING_THE_FIRST_LETTER, BRING_THE_SECOND_LETTER)
                .run(this::giveUp);
        quest.link(URUTU_CHIEF_HATOS, "30568-08.html")
                .atStep(BRING_THE_FIRST_LETTER)
                .run(click -> goOn(click, HATOSS_ORDER_1, HATOSS_ORDER_2, HUNT_THE_SECOND_LETTER, "30568-08.html"));
        quest.link(URUTU_CHIEF_HATOS, "30568-10.html")
                .atStep(BRING_THE_SECOND_LETTER)
                .run(click -> goOn(click, HATOSS_ORDER_2, HATOSS_ORDER_3, HUNT_THE_THIRD_LETTER, "30568-10.html"));

        quest.talk(CENTURION_PARUGON).atStep(MEET_PARUGON).run(this::tellWhereToHunt);

        // Also after its own hunt: a lost letter is found again.
        quest.kill(BARANKA_MESSENGER)
                .atStep(
                        HUNT_THE_FIRST_LETTER,
                        BRING_THE_FIRST_LETTER,
                        HUNT_THE_SECOND_LETTER,
                        BRING_THE_SECOND_LETTER,
                        HUNT_THE_THIRD_LETTER,
                        BRING_THE_THIRD_LETTER)
                .byKiller()
                .run(this::findALetter);
    }

    private void begin(QuestClick click) {
        items.give(click.player(), HATOSS_ORDER_1, 1);
        click.open("30568-04.htm");
    }

    private void tellWhereToHunt(QuestTalk talk) {
        talk.progress().advanceTo(HUNT_THE_FIRST_LETTER);
        talk.open("30580-01.html");
    }

    /** @param missing for who has lost one of the letters since */
    private void show(QuestTalk talk, String page, String missing, int... letters) {
        talk.open(items.hasAll(talk.player(), letters) ? page : missing);
    }

    private void giveUp(QuestClick click) {
        final Player player = click.player();
        items.rewardAdena(player, GIVE_UP_PAY);
        player.tell(new SoundPlayed("ItemSound.quest_giveup"));
        click.progress().drop();
        click.open("30568-07.html");
    }

    private void goOn(QuestClick click, int oldOrder, int newOrder, int step, String page) {
        final Player player = click.player();
        items.takeAll(player, oldOrder);
        items.give(player, newOrder, 1);
        click.progress().advanceQuietlyTo(step);
        click.open(page);
    }

    /** The messenger carries the first letter the player should have by now and has not. */
    private void findALetter(QuestKill kill) {
        final Player player = kill.player();
        final QuestProgress progress = kill.progress();
        final int letter;
        final int huntStep;
        if (!items.has(player, LETTER_TO_HUMAN)) {
            letter = LETTER_TO_HUMAN;
            huntStep = HUNT_THE_FIRST_LETTER;
        } else if (!items.has(player, LETTER_TO_DARK_ELF)
                && !progress.isAtStep(HUNT_THE_FIRST_LETTER, BRING_THE_FIRST_LETTER)) {
            letter = LETTER_TO_DARK_ELF;
            huntStep = HUNT_THE_SECOND_LETTER;
        } else if (!items.has(player, LETTER_TO_ELF)
                && progress.isAtStep(HUNT_THE_THIRD_LETTER, BRING_THE_THIRD_LETTER)) {
            letter = LETTER_TO_ELF;
            huntStep = HUNT_THE_THIRD_LETTER;
        } else {
            return;
        }

        items.give(player, letter, 1);
        if (progress.isAtStep(huntStep)) {
            progress.advanceTo(huntStep + 1);
        } else {
            quests.playFound(player);
        }
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.hasAll(player, LETTER_TO_HUMAN, LETTER_TO_DARK_ELF, LETTER_TO_ELF)) {
            talk.open("30568-10.html");
            return;
        }

        if (player.getLevel() < ROOKIE_UNDER_LEVEL) {
            items.give(player, SOULSHOTS_FOR_BEGINNERS, 7000);
            player.tell(new SoundPlayed("tutorial_voice_026"));
        }
        NewbieGuide.finishErrand(
                player,
                GUIDE_ERRAND,
                NpcStringId.ACQUISITION_OF_RACE_SPECIFIC_WEAPON_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        quests.rewardExperience(player, 34565, 2962);
        items.rewardAdena(player, 14666);
        items.give(player, LESSER_HEALING_POTION, 100);
        for (int crystal : ECHO_CRYSTALS) {
            items.give(player, crystal, 10);
        }
        items.give(player, BUTCHER, 1);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30568-11.html");
    }
}
