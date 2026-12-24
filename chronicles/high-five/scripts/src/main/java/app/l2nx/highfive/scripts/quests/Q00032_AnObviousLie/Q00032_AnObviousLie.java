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
package app.l2nx.highfive.scripts.quests.Q00032_AnObviousLie;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * An Obvious Lie (32).
 * @author Janiko
 */
@RequiredArgsConstructor
public final class Q00032_AnObviousLie implements Script {
    // NPCs
    private static final int MAXIMILIAN = 30120;
    private static final int GENTLER = 30094;
    private static final int MIKI_THE_CAT = 31706;

    // Monster
    private static final int ALLIGATOR = 20135;

    // Items
    private static final int MAP_OF_GENTLER = 7165;
    private static final int MEDICINAL_HERB = 7166;
    private static final int SPIRIT_ORE = 3031;
    private static final int THREAD = 1868;
    private static final int SUEDE = 1866;

    // Misc
    private static final int MIN_LEVEL = 45;
    private static final int HERBS = 20;
    private static final int ORE = 500;
    private static final List<ItemHolder> MATERIALS = List.of(Items.item(THREAD, 1000), Items.item(SUEDE, 500));

    // Rewards, by the link that chooses them
    private static final Map<String, Integer> EARS = Map.of(
            "cat", 6843, // Cat Ears
            "raccoon", 7680, // Raccoon ears
            "rabbit", 7683); // Rabbit ears

    private static final int MEET_GENTLER = 1;
    private static final int FIND_MIKI = 2;
    private static final int COLLECT_HERBS = 3;
    private static final int DELIVER_HERBS = 4;
    private static final int COLLECT_SPIRIT_ORE = 5;
    private static final int ASK_FOR_PAYMENT = 6;
    private static final int RETURN_TO_GENTLER = 7;
    private static final int COLLECT_MATERIALS = 8;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 32).items(MAP_OF_GENTLER, MEDICINAL_HERB);

        quest.start(MAXIMILIAN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30120-03.htm")
                .offer("30120-01.htm")
                .accept("30120-02.html");
        quest.talk(MAXIMILIAN).atStep(MEET_GENTLER).open("30120-04.html");

        quest.talk(GENTLER).atStep(MEET_GENTLER).open("30094-01.html");
        quest.talk(GENTLER).atStep(FIND_MIKI).open("30094-03.html");
        quest.giveAgain(items, GENTLER, MAP_OF_GENTLER, FIND_MIKI);
        quest.talk(GENTLER)
                .atStep(DELIVER_HERBS)
                .run(talk -> talk.open(hasHerbs(talk.player()) ? "30094-04.html" : "30094-05.html"));
        quest.talk(GENTLER)
                .atStep(COLLECT_SPIRIT_ORE)
                .run(talk -> talk.open(hasOre(talk.player()) ? "30094-07.html" : "30094-08.html"));
        quest.talk(GENTLER).atStep(ASK_FOR_PAYMENT).open("30094-10.html");
        quest.talk(GENTLER).atStep(RETURN_TO_GENTLER).open("30094-11.html");
        quest.talk(GENTLER).atStep(COLLECT_MATERIALS).run(this::askForMaterials);
        quest.link(GENTLER, "30094-02.html").atStep(MEET_GENTLER).run(this::takeTheMap);
        quest.link(GENTLER, "30094-06.html").atStep(DELIVER_HERBS).run(this::deliverHerbs);
        quest.link(GENTLER, "30094-09.html").atStep(COLLECT_SPIRIT_ORE).run(this::deliverOre);
        quest.link(GENTLER, "30094-12.html").atStep(RETURN_TO_GENTLER).run(this::promiseAnOrnament);
        quest.link(GENTLER, "30094-15.html").atStep(COLLECT_MATERIALS).open();
        EARS.forEach((link, ears) ->
                quest.link(GENTLER, link).atStep(COLLECT_MATERIALS).run(click -> makeEars(click, ears)));

        quest.talk(MIKI_THE_CAT).atStep(FIND_MIKI).run(this::meetMiki);
        quest.talk(MIKI_THE_CAT)
                .atStep(COLLECT_HERBS, DELIVER_HERBS, COLLECT_SPIRIT_ORE)
                .open("31706-03.html");
        quest.talk(MIKI_THE_CAT).atStep(ASK_FOR_PAYMENT).open("31706-04.html");
        quest.talk(MIKI_THE_CAT).atStep(RETURN_TO_GENTLER).open("31706-06.html");
        quest.link(MIKI_THE_CAT, "31706-02.html").atStep(FIND_MIKI).run(this::handOverTheMap);
        quest.link(MIKI_THE_CAT, "31706-05.html").atStep(ASK_FOR_PAYMENT).run(this::denyTheContract);

        quest.kill(ALLIGATOR)
                .atStep(COLLECT_HERBS, DELIVER_HERBS)
                .byRandomMember(player -> !hasHerbs(player))
                .run(this::collect);
    }

    private boolean hasHerbs(Player player) {
        return items.count(player, MEDICINAL_HERB) >= HERBS;
    }

    private boolean hasOre(Player player) {
        return items.count(player, SPIRIT_ORE) >= ORE;
    }

    private void takeTheMap(QuestClick click) {
        items.give(click.player(), MAP_OF_GENTLER, 1);
        click.progress().advanceTo(FIND_MIKI);
        click.open("30094-02.html");
    }

    private void meetMiki(QuestTalk talk) {
        if (items.has(talk.player(), MAP_OF_GENTLER)) {
            talk.open("31706-01.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void handOverTheMap(QuestClick click) {
        if (!items.has(click.player(), MAP_OF_GENTLER)) {
            return;
        }

        items.takeAll(click.player(), MAP_OF_GENTLER);
        click.progress().advanceTo(COLLECT_HERBS);
        click.open("31706-02.html");
    }

    private void collect(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), MEDICINAL_HERB, 1, HERBS)) {
            kill.progress().advanceQuietlyTo(DELIVER_HERBS);
        }
    }

    private void deliverHerbs(QuestClick click) {
        if (items.take(click.player(), MEDICINAL_HERB, HERBS)) {
            click.progress().advanceTo(COLLECT_SPIRIT_ORE);
            click.open("30094-06.html");
        }
    }

    private void deliverOre(QuestClick click) {
        if (items.take(click.player(), SPIRIT_ORE, ORE)) {
            click.progress().advanceTo(ASK_FOR_PAYMENT);
            click.open("30094-09.html");
        }
    }

    private void denyTheContract(QuestClick click) {
        click.progress().advanceTo(RETURN_TO_GENTLER);
        click.open("31706-05.html");
    }

    private void promiseAnOrnament(QuestClick click) {
        click.progress().advanceTo(COLLECT_MATERIALS);
        click.open("30094-12.html");
    }

    private void askForMaterials(QuestTalk talk) {
        final boolean all = MATERIALS.stream()
                .allMatch(material -> items.count(talk.player(), material.getId()) >= material.getCount());
        talk.open(all ? "30094-13.html" : "30094-14.html");
    }

    private void makeEars(QuestClick click, int ears) {
        if (!items.take(click.player(), MATERIALS)) {
            click.open("30094-17.html");
            return;
        }

        items.give(click.player(), ears, 1);
        click.progress().finish();
        click.open("30094-16.html");
    }
}
