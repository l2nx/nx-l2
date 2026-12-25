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
package app.l2nx.highfive.scripts.quests.Q00105_SkirmishWithOrcs;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Skimirish with Orcs (105)
 * @author Janiko
 */
@RequiredArgsConstructor
public final class Q00105_SkirmishWithOrcs implements Script {
    // NPC
    private static final int KENDNELL = 30218;

    // Items
    private static final int RED_SUNSET_STAFF = 754;
    private static final int RED_SUNSET_SWORD = 981;
    private static final int LESSER_HEALING_POTION = 1060;
    private static final int SOULSHOT_NO_GRADE = 1835;
    private static final int KENDELLS_1ST_ORDER = 1836;
    private static final int KENDELLS_2ND_ORDER = 1837;
    private static final int KENDELLS_3RD_ORDER = 1838;
    private static final int KENDELLS_4TH_ORDER = 1839;
    private static final int KENDELLS_5TH_ORDER = 1840;
    private static final int KENDELLS_6TH_ORDER = 1841;
    private static final int KENDELLS_7TH_ORDER = 1842;
    private static final int KENDELLS_8TH_ORDER = 1843;
    private static final int KABOO_CHIEFS_1ST_TORQUE = 1844;
    private static final int KABOO_CHIEFS_2ND_TORQUE = 1845;
    private static final int SPIRITSHOT_NO_GRADE = 2509;
    private static final int SOULSHOTS_FOR_BEGINNERS = 5789;
    private static final int SPIRITSHOTS_FOR_BEGINNERS = 5790;
    private static final int[] ECHO_CRYSTALS = {
        4412, // Theme of Battle
        4413, // Theme of Love
        4414, // Theme of Solitude
        4415, // Theme of Feast
        4416 // Theme of Celebration
    };

    // Monsters: the Kaboo Chiefs and the order that names each
    private static final Map<Integer, Integer> FIRST_CHIEFS = Map.of(
            27059, KENDELLS_1ST_ORDER,
            27060, KENDELLS_2ND_ORDER,
            27061, KENDELLS_3RD_ORDER,
            27062, KENDELLS_4TH_ORDER);
    private static final Map<Integer, Integer> SECOND_CHIEFS = Map.of(
            27064, KENDELLS_5TH_ORDER,
            27065, KENDELLS_6TH_ORDER,
            27067, KENDELLS_7TH_ORDER,
            27068, KENDELLS_8TH_ORDER);

    // Misc
    private static final int MIN_LEVEL = 10;
    private static final int ROOKIE_UNDER_LEVEL = 25;
    private static final int ORDERS_OF_A_KIND = 4;
    private static final int GUIDE_ERRAND = 100000;
    /** The item id of the order given last. */
    private static final QuestCounter ORDER = QuestCounter.named("order");

    private static final int HUNT_THE_FIRST_CHIEF = 1;
    private static final int REPORT_THE_FIRST_CHIEF = 2;
    private static final int HUNT_THE_SECOND_CHIEF = 3;
    private static final int REPORT_THE_SECOND_CHIEF = 4;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 105)
                .items(
                        KENDELLS_1ST_ORDER,
                        KENDELLS_2ND_ORDER,
                        KENDELLS_3RD_ORDER,
                        KENDELLS_4TH_ORDER,
                        KENDELLS_5TH_ORDER,
                        KENDELLS_6TH_ORDER,
                        KENDELLS_7TH_ORDER,
                        KENDELLS_8TH_ORDER,
                        KABOO_CHIEFS_1ST_TORQUE,
                        KABOO_CHIEFS_2ND_TORQUE);

        quest.start(KENDNELL)
                .requires(player -> player.getRace() == Race.ELF, "30218-01.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30218-02.htm")
                .offer("30218-03.htm")
                .accept("30218-04.html", this::begin);
        quest.link(KENDNELL, "30218-05.html")
                .atStep(HUNT_THE_FIRST_CHIEF, REPORT_THE_FIRST_CHIEF, HUNT_THE_SECOND_CHIEF, REPORT_THE_SECOND_CHIEF)
                .open();
        quest.talk(KENDNELL).atStep(HUNT_THE_FIRST_CHIEF).open("30218-06.html");
        quest.talk(KENDNELL).atStep(REPORT_THE_FIRST_CHIEF).run(this::giveTheSecondOrder);
        quest.talk(KENDNELL).atStep(HUNT_THE_SECOND_CHIEF).open("30218-08.html");
        quest.talk(KENDNELL).atStep(REPORT_THE_SECOND_CHIEF).run(this::reward);

        FIRST_CHIEFS.forEach((chief, order) -> {
            quest.giveAgain(
                    items,
                    KENDNELL,
                    order,
                    progress -> progress.get(ORDER) == order,
                    HUNT_THE_FIRST_CHIEF,
                    REPORT_THE_FIRST_CHIEF);
            // Also at the next step: who has lost the torque since then takes it again.
            quest.kill(chief)
                    .atStep(HUNT_THE_FIRST_CHIEF, REPORT_THE_FIRST_CHIEF)
                    .byKiller()
                    .run(kill -> takeTheTorque(kill, order, KABOO_CHIEFS_1ST_TORQUE, REPORT_THE_FIRST_CHIEF));
        });
        SECOND_CHIEFS.forEach((chief, order) -> {
            quest.giveAgain(
                    items,
                    KENDNELL,
                    order,
                    progress -> progress.get(ORDER) == order,
                    HUNT_THE_SECOND_CHIEF,
                    REPORT_THE_SECOND_CHIEF);
            quest.kill(chief)
                    .atStep(HUNT_THE_SECOND_CHIEF, REPORT_THE_SECOND_CHIEF)
                    .byKiller()
                    .run(kill -> takeTheTorque(kill, order, KABOO_CHIEFS_2ND_TORQUE, REPORT_THE_SECOND_CHIEF));
        });
    }

    private void begin(QuestClick click) {
        // The old quest left them in the bag of who gave it up.
        items.takeAll(click.player(), KABOO_CHIEFS_1ST_TORQUE, KABOO_CHIEFS_2ND_TORQUE);
        final int order = KENDELLS_1ST_ORDER + ClockBridge.random().nextInt(ORDERS_OF_A_KIND);
        items.give(click.player(), order, 1);
        click.progress().set(ORDER, order);
        click.open("30218-04.html");
    }

    private void takeTheTorque(QuestKill kill, int order, int torque, int nextStep) {
        final Player player = kill.player();
        if (items.has(player, order) && !items.has(player, torque)) {
            items.give(player, torque, 1);
            kill.progress().advanceTo(nextStep);
        }
    }

    private void giveTheSecondOrder(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, KABOO_CHIEFS_1ST_TORQUE, 1)) {
            talk.open("30218-06.html");
            return;
        }

        items.takeAll(player, KENDELLS_1ST_ORDER, KENDELLS_2ND_ORDER, KENDELLS_3RD_ORDER, KENDELLS_4TH_ORDER);
        final int order = KENDELLS_5TH_ORDER + ClockBridge.random().nextInt(ORDERS_OF_A_KIND);
        items.give(player, order, 1);
        talk.progress().set(ORDER, order);
        talk.progress().advanceTo(HUNT_THE_SECOND_CHIEF);
        talk.open("30218-07.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, KABOO_CHIEFS_2ND_TORQUE)) {
            talk.open("30218-08.html");
            return;
        }

        items.give(player, LESSER_HEALING_POTION, 100);
        for (int crystal : ECHO_CRYSTALS) {
            items.give(player, crystal, 10);
        }
        if (player.isMageClass()) {
            items.give(player, SPIRITSHOT_NO_GRADE, 500);
            items.give(player, RED_SUNSET_STAFF, 1);
        } else {
            items.give(player, SOULSHOT_NO_GRADE, 1000);
            items.give(player, RED_SUNSET_SWORD, 1);
        }
        if (player.getLevel() < ROOKIE_UNDER_LEVEL) {
            if (player.isMageClass()) {
                items.give(player, SPIRITSHOTS_FOR_BEGINNERS, 3000);
                player.tell(new SoundPlayed("tutorial_voice_027"));
            } else {
                items.give(player, SOULSHOTS_FOR_BEGINNERS, 7000);
                player.tell(new SoundPlayed("tutorial_voice_026"));
            }
        }
        quests.celebrate(player);
        NewbieGuide.finishErrand(
                player,
                GUIDE_ERRAND,
                NpcStringId.ACQUISITION_OF_RACE_SPECIFIC_WEAPON_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        items.rewardAdena(player, 17599);
        quests.rewardExperience(player, 41478, 3555);
        talk.progress().finish();
        talk.open("30218-09.html");
    }
}
