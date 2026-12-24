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
package app.l2nx.highfive.scripts.quests.Q00347_GoGetTheCalculator;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Go Get the Calculator (347)
 * @author Mobius
 */
@RequiredArgsConstructor
public final class Q00347_GoGetTheCalculator implements Script {
    // NPCs
    private static final int BRUNON = 30526;
    private static final int SILVERA = 30527;
    private static final int SPIRON = 30532;
    private static final int BALANKI = 30533;

    // Items
    private static final int STOLEN_CALCULATOR = 4285;
    private static final int GEMSTONE = 4286;

    // Monster
    private static final int GEMSTONE_BEAST = 20540;

    // Reward
    private static final int CALCULATOR = 4393;
    private static final int ADENA = 1500;

    // Misc
    private static final int MIN_LEVEL = 12;
    private static final int PRICE_OF_THE_HINT = 100;
    private static final int GEMSTONES = 10;
    private static final double CHANCE = 0.4;

    // The two guilds are asked in any order.
    private static final int ASK_THE_GUILDS = 1;
    private static final int HEARD_OF_THE_DWARF = 2;
    private static final int HEARD_THAT_IT_IS_CLOSE = 3;
    private static final int MEET_SILVERA = 4;
    private static final int COLLECT_GEMSTONES = 5;
    private static final int TAKE_THE_CALCULATOR = 6;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 347).items(STOLEN_CALCULATOR, GEMSTONE);

        quest.start(BRUNON)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30526-02.html")
                .offer("30526-01.htm")
                .pages("30526-03.htm", "30526-04.htm", "30526-05.htm", "30526-06.htm", "30526-07.htm")
                .accept("30526-08.htm");
        quest.talk(BRUNON).atStep(ASK_THE_GUILDS).open("30526-13.html");
        quest.talk(BRUNON).atStep(HEARD_OF_THE_DWARF, HEARD_THAT_IT_IS_CLOSE).open("30526-14.html");
        quest.talk(BRUNON).atStep(MEET_SILVERA, COLLECT_GEMSTONES).open("30526-15.html");
        quest.talk(BRUNON).atStep(TAKE_THE_CALCULATOR).open("30526-09.html");
        quest.link(BRUNON, "30526-10.html").atStep(TAKE_THE_CALCULATOR).run(this::giveTheCalculator);
        quest.link(BRUNON, "30526-11.html").atStep(TAKE_THE_CALCULATOR).run(this::payAdena);

        quest.talk(SPIRON).atStep(ASK_THE_GUILDS, HEARD_OF_THE_DWARF).open("30532-01.html");
        quest.link(SPIRON, "30532-02.html")
                .atStep(ASK_THE_GUILDS, HEARD_OF_THE_DWARF)
                .run(this::hearSpiron);
        quest.link(SPIRON, "30532-03.html", "30532-04.html")
                .atStep(ASK_THE_GUILDS, HEARD_OF_THE_DWARF)
                .open();
        quest.talk(SPIRON)
                .atStep(HEARD_THAT_IT_IS_CLOSE, MEET_SILVERA, COLLECT_GEMSTONES, TAKE_THE_CALCULATOR)
                .open("30532-05.html");

        quest.talk(BALANKI).atStep(ASK_THE_GUILDS, HEARD_THAT_IT_IS_CLOSE).open("30533-01.html");
        quest.link(BALANKI, "30533-02.html")
                .atStep(ASK_THE_GUILDS, HEARD_THAT_IT_IS_CLOSE)
                .run(this::payForTheHint);
        quest.talk(BALANKI)
                .atStep(HEARD_OF_THE_DWARF, MEET_SILVERA, COLLECT_GEMSTONES, TAKE_THE_CALCULATOR)
                .open("30533-04.html");

        quest.talk(SILVERA)
                .atStep(ASK_THE_GUILDS, HEARD_OF_THE_DWARF, HEARD_THAT_IT_IS_CLOSE)
                .open("30527-01.html");
        quest.talk(SILVERA).atStep(MEET_SILVERA).run(this::askForGemstones);
        quest.talk(SILVERA).atStep(COLLECT_GEMSTONES).run(this::tradeGemstones);
        quest.talk(SILVERA).atStep(TAKE_THE_CALCULATOR).open("30527-05.html");

        quest.kill(GEMSTONE_BEAST)
                .atStep(COLLECT_GEMSTONES)
                .byRandomMember(player -> !hasGemstones(player))
                .run(kill -> items.collect(kill.player(), kill.npc(), GEMSTONE, 1, GEMSTONES, CHANCE));
    }

    private void hearSpiron(QuestClick click) {
        click.progress()
                .advanceTo(click.progress().isAtStep(HEARD_OF_THE_DWARF) ? MEET_SILVERA : HEARD_THAT_IT_IS_CLOSE);
        click.open("30532-02.html");
    }

    private void payForTheHint(QuestClick click) {
        if (!items.take(click.player(), Inventory.ADENA_ID, PRICE_OF_THE_HINT)) {
            click.open("30533-03.html");
            return;
        }

        click.progress()
                .advanceTo(click.progress().isAtStep(HEARD_THAT_IT_IS_CLOSE) ? MEET_SILVERA : HEARD_OF_THE_DWARF);
        click.open("30533-02.html");
    }

    private void askForGemstones(QuestTalk talk) {
        talk.progress().advanceTo(COLLECT_GEMSTONES);
        talk.open("30527-02.html");
    }

    private boolean hasGemstones(Player player) {
        return items.count(player, GEMSTONE) >= GEMSTONES;
    }

    private void tradeGemstones(QuestTalk talk) {
        if (!hasGemstones(talk.player())) {
            talk.open("30527-04.html");
            return;
        }

        items.takeAll(talk.player(), GEMSTONE);
        items.give(talk.player(), STOLEN_CALCULATOR, 1);
        talk.progress().advanceTo(TAKE_THE_CALCULATOR);
        talk.open("30527-03.html");
    }

    private void giveTheCalculator(QuestClick click) {
        items.reward(click.player(), CALCULATOR, 1);
        click.progress().finishRepeatable();
        click.open("30526-10.html");
    }

    private void payAdena(QuestClick click) {
        items.rewardAdena(click.player(), ADENA);
        click.progress().finishRepeatable();
        click.open("30526-11.html");
    }
}
