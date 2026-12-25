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
package app.l2nx.highfive.scripts.quests.Q00106_ForgottenTruth;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import lombok.RequiredArgsConstructor;

/**
 * Forgotten Truth (106)
 * @author Janiko
 */
@RequiredArgsConstructor
public final class Q00106_ForgottenTruth implements Script {
    // NPCs
    private static final int THIFIELL = 30358;
    private static final int KARTA = 30133;

    // Monster
    private static final int TUMRAN_ORC_BRIGAND = 27070;

    // Items
    private static final int ONYX_TALISMAN1 = 984;
    private static final int ONYX_TALISMAN2 = 985;
    private static final int ANCIENT_SCROLL = 986;
    private static final int ANCIENT_CLAY_TABLET = 987;
    private static final int KARTAS_TRANSLATION = 988;
    private static final int ELDRITCH_DAGGER = 989;
    private static final int LESSER_HEALING_POTION = 1060;
    private static final int SOULSHOT_NO_GRADE = 1835;
    private static final int ELDRITCH_STAFF = 2373;
    private static final int SPIRITSHOT_NO_GRADE = 2509;
    private static final int SPIRITSHOTS_FOR_BEGINNERS = 5790;
    private static final int[] ECHO_CRYSTALS = {
        4412, // Theme of Battle
        4413, // Theme of Love
        4414, // Theme of Solitude
        4415, // Theme of Feast
        4416 // Theme of Celebration
    };

    // Misc
    private static final int MIN_LEVEL = 10;
    private static final int ROOKIE_UNDER_LEVEL = 25;
    private static final double FIND_CHANCE = 0.2;
    private static final int GUIDE_ERRAND = 100000;

    private static final int SEE_KARTIA = 1;
    private static final int HUNT_THE_ORCS = 2;
    private static final int RETURN_TO_KARTIA = 3;
    private static final int DELIVER_THE_TRANSLATION = 4;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 106)
                .items(KARTAS_TRANSLATION, ONYX_TALISMAN1, ONYX_TALISMAN2, ANCIENT_SCROLL, ANCIENT_CLAY_TABLET);

        quest.start(THIFIELL)
                .requires(player -> player.getRace() == Race.DARK_ELF, "30358-01.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30358-02.htm")
                .offer("30358-03.htm")
                .pages("30358-04.htm")
                .accept("30358-05.htm", this::begin);
        quest.talk(THIFIELL).atStep(SEE_KARTIA, HUNT_THE_ORCS, RETURN_TO_KARTIA).open("30358-06.html");
        quest.talk(THIFIELL).atStep(DELIVER_THE_TRANSLATION).run(this::reward);

        quest.talk(KARTA).atStep(SEE_KARTIA).run(this::takeTheTalisman);
        quest.talk(KARTA).atStep(HUNT_THE_ORCS).open("30133-02.html");
        quest.talk(KARTA).atStep(RETURN_TO_KARTIA).run(this::translate);
        quest.talk(KARTA).atStep(DELIVER_THE_TRANSLATION).open("30133-04.html");

        quest.giveAgain(items, THIFIELL, ONYX_TALISMAN1, SEE_KARTIA);
        quest.giveAgain(items, KARTA, KARTAS_TRANSLATION, DELIVER_THE_TRANSLATION);

        // Also at the next step: who has lost a find since then makes it again.
        quest.kill(TUMRAN_ORC_BRIGAND)
                .atStep(HUNT_THE_ORCS, RETURN_TO_KARTIA)
                .byKiller()
                .run(this::searchTheOrc);
    }

    private void begin(QuestClick click) {
        items.give(click.player(), ONYX_TALISMAN1, 1);
        click.open("30358-05.htm");
    }

    private void takeTheTalisman(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, ONYX_TALISMAN1, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(player, ONYX_TALISMAN2, 1);
        talk.progress().advanceTo(HUNT_THE_ORCS);
        talk.open("30133-01.html");
    }

    private void searchTheOrc(QuestKill kill) {
        final Player player = kill.player();
        if (items.hasAll(player, ANCIENT_SCROLL, ANCIENT_CLAY_TABLET)) {
            return;
        }

        final int find = items.has(player, ANCIENT_SCROLL) ? ANCIENT_CLAY_TABLET : ANCIENT_SCROLL;
        if (items.collect(player, kill.npc(), find, 1, 1, FIND_CHANCE)
                && items.hasAll(player, ANCIENT_SCROLL, ANCIENT_CLAY_TABLET)) {
            kill.progress().advanceQuietlyTo(RETURN_TO_KARTIA);
        }
    }

    private void translate(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.hasAll(player, ANCIENT_SCROLL, ANCIENT_CLAY_TABLET)) {
            talk.open("30133-02.html");
            return;
        }

        items.takeAll(player, ANCIENT_SCROLL, ANCIENT_CLAY_TABLET, ONYX_TALISMAN2);
        items.give(player, KARTAS_TRANSLATION, 1);
        talk.progress().advanceTo(DELIVER_THE_TRANSLATION);
        talk.open("30133-03.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, KARTAS_TRANSLATION)) {
            talk.openNothingHere();
            return;
        }

        // A fighter of low level gets no beginner's shots here.
        if ((player.getLevel() < ROOKIE_UNDER_LEVEL) && player.isMageClass()) {
            items.give(player, SPIRITSHOTS_FOR_BEGINNERS, 3000);
            player.tell(new SoundPlayed("tutorial_voice_027"));
        }
        if (player.isMageClass()) {
            items.give(player, SPIRITSHOT_NO_GRADE, 500);
        } else {
            items.give(player, SOULSHOT_NO_GRADE, 1000);
        }
        items.give(player, LESSER_HEALING_POTION, 100);
        for (int crystal : ECHO_CRYSTALS) {
            items.give(player, crystal, 10);
        }
        NewbieGuide.finishErrand(
                player,
                GUIDE_ERRAND,
                NpcStringId.ACQUISITION_OF_RACE_SPECIFIC_WEAPON_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        items.rewardAdena(player, 10266);
        quests.rewardExperience(player, 24195, 2074);
        items.give(player, player.isMageClass() ? ELDRITCH_STAFF : ELDRITCH_DAGGER, 1);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30358-07.html");
    }
}
