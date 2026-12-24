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
package app.l2nx.highfive.scripts.quests.Q00357_WarehouseKeepersAmbition;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Warehouse Keeper's Ambition (357)
 * @author Janiko, Mobius
 */
@RequiredArgsConstructor
public final class Q00357_WarehouseKeepersAmbition implements Script {
    // NPC
    private static final int SILVA = 30686;

    // Item
    private static final int JADE_CRYSTAL = 5867;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_CRYSTAL = Map.of(
            20594, 0.577, // Forest Runner
            20595, 0.6, // Fline Elder
            20596, 0.638, // Liele Elder
            20597, 0.062); // Valley Treant Elder

    // Misc
    private static final int MIN_LEVEL = 47;
    private static final int CRYSTAL_ADENA = 425;
    private static final int CRYSTALS_FOR_BIG_BONUS = 100;
    private static final int SMALL_BONUS = 13500;
    private static final int BIG_BONUS = 40500;
    private static final int NO_LIMIT = 0;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 357).items(JADE_CRYSTAL);

        quest.start(SILVA)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30686-01.html")
                .offer("30686-02.htm")
                .pages("30686-03.htm", "30686-04.htm")
                .accept("30686-05.htm");
        quest.talk(SILVA).atAnyStep().run(this::greet);
        quest.link(SILVA, "30686-10.html").atAnyStep().open();
        quest.link(SILVA, "30686-09.html").atAnyStep().run(this::reward);
        quest.link(SILVA, "30686-11.html").atAnyStep().run(this::quit);

        CHANCES_OF_A_CRYSTAL.forEach((monster, chance) ->
                quest.kill(monster).atAnyStep().byRandomMember().run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chance) {
        items.collect(kill.player(), kill.npc(), JADE_CRYSTAL, 1, NO_LIMIT, chance);
    }

    private void greet(QuestTalk talk) {
        talk.open(items.has(talk.player(), JADE_CRYSTAL) ? "30686-07.html" : "30686-06.html");
    }

    private void reward(QuestClick click) {
        final long crystals = items.count(click.player(), JADE_CRYSTAL);
        if (crystals > 0) {
            final boolean many = crystals >= CRYSTALS_FOR_BIG_BONUS;
            items.rewardAdena(click.player(), (crystals * CRYSTAL_ADENA) + (many ? BIG_BONUS : SMALL_BONUS));
            items.takeAll(click.player(), JADE_CRYSTAL);
            click.open(many ? "30686-09.html" : "30686-08.html");
        }
    }

    private void quit(QuestClick click) {
        final long crystals = items.count(click.player(), JADE_CRYSTAL);
        if (crystals > 0) {
            final int bonus = crystals >= CRYSTALS_FOR_BIG_BONUS ? BIG_BONUS : 0;
            items.rewardAdena(click.player(), (crystals * CRYSTAL_ADENA) + bonus);
        }
        click.progress().finishRepeatable();
        click.open("30686-11.html");
    }
}
