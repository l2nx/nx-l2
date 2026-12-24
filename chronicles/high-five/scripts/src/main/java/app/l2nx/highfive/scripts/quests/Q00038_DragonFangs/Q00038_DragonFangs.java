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
package app.l2nx.highfive.scripts.quests.Q00038_DragonFangs;

import app.l2nx.highfive.clock.ClockBridge;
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
 * Dragon Fangs (38)
 * @author Janiko
 */
@RequiredArgsConstructor
public final class Q00038_DragonFangs implements Script {
    // NPCs
    private static final int IRIS = 30034;
    private static final int MAGISTER_ROHMER = 30344;
    private static final int GUARD_LUIS = 30386;

    // Monsters
    private static final int LIZARDMAN_SENTINEL = 21100;
    private static final int LIZARDMAN_SHAMAN = 21101;
    private static final int LIZARDMAN_LEADER = 20356;
    private static final int LIZARDMAN_SUB_LEADER = 20357;

    // Items
    private static final int FEATHER = 7173;
    private static final int TOTEM_TOOTH_1ST = 7174;
    private static final int TOTEM_TOOTH_2ND = 7175;
    private static final int LETTER_1ST = 7176;
    private static final int LETTER_2ND = 7177;

    // Rewards
    private static final int BONE_HELMET = 45;
    private static final int LEATHER_GAUNTLET = 605;
    private static final int ASPIS = 627;
    private static final int BLUE_BUCKSKIN_BOOTS = 1123;

    // Misc
    private static final int MIN_LEVEL = 19;
    private static final int FEATHERS = 100;
    private static final int TEETH = 50;
    private static final double TOOTH_CHANCE = 0.5;

    private static final int COLLECT_FEATHERS = 1;
    private static final int RETURN_TO_LUIS = 2;
    private static final int SHOW_THE_TOOTH = 3;
    private static final int ASK_ROHMER = 4;
    private static final int BRING_BACK_THE_REFERENCE = 5;
    private static final int COLLECT_TEETH = 6;
    private static final int RETURN_THE_TEETH = 7;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 38).items(FEATHER, TOTEM_TOOTH_1ST, TOTEM_TOOTH_2ND, LETTER_1ST, LETTER_2ND);

        quest.start(GUARD_LUIS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30386-02.htm")
                .offer("30386-01.htm")
                .accept("30386-03.htm");
        quest.talk(GUARD_LUIS).atStep(COLLECT_FEATHERS).open("30386-05.html");
        quest.talk(GUARD_LUIS).atStep(RETURN_TO_LUIS).run(this::reportToLuis);
        quest.talk(GUARD_LUIS).atStep(SHOW_THE_TOOTH).open("30386-08.html");
        quest.giveAgain(items, GUARD_LUIS, TOTEM_TOOTH_1ST, SHOW_THE_TOOTH);
        quest.link(GUARD_LUIS, "30386-06.html").atStep(RETURN_TO_LUIS).run(this::handOverFeathers);

        quest.talk(IRIS).atStep(SHOW_THE_TOOTH).open("30034-01.html");
        quest.talk(IRIS).atStep(ASK_ROHMER).open("30034-04.html");
        quest.giveAgain(items, IRIS, LETTER_1ST, ASK_ROHMER);
        quest.talk(IRIS).atStep(BRING_BACK_THE_REFERENCE).open("30034-05.html");
        quest.talk(IRIS).atStep(COLLECT_TEETH).open("30034-09.html");
        quest.talk(IRIS).atStep(RETURN_THE_TEETH).run(this::reportToIris);
        quest.link(IRIS, "30034-02.html").atStep(SHOW_THE_TOOTH).run(this::showTheTooth);
        quest.link(IRIS, "30034-06.html").atStep(BRING_BACK_THE_REFERENCE).run(this::deliverTheReference);
        quest.link(IRIS, "30034-10.html").atStep(RETURN_THE_TEETH).run(this::reward);

        quest.talk(MAGISTER_ROHMER).atStep(ASK_ROHMER).open("30344-01.html");
        quest.talk(MAGISTER_ROHMER).atStep(BRING_BACK_THE_REFERENCE).open("30344-04.html");
        quest.giveAgain(items, MAGISTER_ROHMER, LETTER_2ND, BRING_BACK_THE_REFERENCE);
        quest.link(MAGISTER_ROHMER, "30344-02.html").atStep(ASK_ROHMER).run(this::receiveTheReference);

        quest.kill(LIZARDMAN_SUB_LEADER, LIZARDMAN_SENTINEL)
                .atStep(COLLECT_FEATHERS, RETURN_TO_LUIS)
                .byRandomMember(player -> items.count(player, FEATHER) < FEATHERS)
                .run(this::collectFeather);
        quest.kill(LIZARDMAN_LEADER, LIZARDMAN_SHAMAN)
                .atStep(COLLECT_TEETH, RETURN_THE_TEETH)
                .byRandomMember(player -> items.count(player, TOTEM_TOOTH_2ND) < TEETH)
                .run(this::collectTooth);
    }

    private void reportToLuis(QuestTalk talk) {
        if (items.count(talk.player(), FEATHER) >= FEATHERS) {
            talk.open("30386-04.html");
        } else {
            talk.open("30386-05.html");
        }
    }

    private void handOverFeathers(QuestClick click) {
        if (items.count(click.player(), FEATHER) < FEATHERS) {
            click.open("30386-07.html");
            return;
        }

        click.progress().advanceTo(SHOW_THE_TOOTH);
        items.take(click.player(), FEATHER, FEATHERS);
        items.give(click.player(), TOTEM_TOOTH_1ST, 1);
        click.open("30386-06.html");
    }

    private void showTheTooth(QuestClick click) {
        if (!items.has(click.player(), TOTEM_TOOTH_1ST)) {
            click.open("30034-03.html");
            return;
        }

        click.progress().advanceTo(ASK_ROHMER);
        items.take(click.player(), TOTEM_TOOTH_1ST, 1);
        items.give(click.player(), LETTER_1ST, 1);
        click.open("30034-02.html");
    }

    private void receiveTheReference(QuestClick click) {
        if (!items.has(click.player(), LETTER_1ST)) {
            click.open("30344-03.html");
            return;
        }

        click.progress().advanceTo(BRING_BACK_THE_REFERENCE);
        items.take(click.player(), LETTER_1ST, 1);
        items.give(click.player(), LETTER_2ND, 1);
        click.open("30344-02.html");
    }

    private void deliverTheReference(QuestClick click) {
        if (!items.has(click.player(), LETTER_2ND)) {
            click.open("30034-07.html");
            return;
        }

        click.progress().advanceTo(COLLECT_TEETH);
        items.take(click.player(), LETTER_2ND, 1);
        click.open("30034-06.html");
    }

    private void reportToIris(QuestTalk talk) {
        if (items.count(talk.player(), TOTEM_TOOTH_2ND) >= TEETH) {
            talk.open("30034-08.html");
        } else {
            talk.open("30034-09.html");
        }
    }

    private void reward(QuestClick click) {
        if (items.count(click.player(), TOTEM_TOOTH_2ND) < TEETH) {
            click.open("30034-11.html");
            return;
        }

        quests.rewardExperience(click.player(), 435117, 23977);
        final int draw = ClockBridge.random().nextInt(1000);
        if (draw < 250) {
            give(click, BONE_HELMET, 5200);
        } else if (draw < 500) {
            give(click, ASPIS, 1500);
        } else if (draw < 750) {
            give(click, BLUE_BUCKSKIN_BOOTS, 3200);
        } else {
            give(click, LEATHER_GAUNTLET, 3200);
        }
        click.progress().finish();
        click.open("30034-10.html");
    }

    private void give(QuestClick click, int armor, int adena) {
        items.reward(click.player(), armor, 1);
        items.rewardAdena(click.player(), adena);
    }

    private void collectFeather(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), FEATHER, 1, FEATHERS)) {
            kill.progress().advanceQuietlyTo(RETURN_TO_LUIS);
        }
    }

    private void collectTooth(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), TOTEM_TOOTH_2ND, 1, TEETH, TOOTH_CHANCE)) {
            kill.progress().advanceQuietlyTo(RETURN_THE_TEETH);
        }
    }
}
