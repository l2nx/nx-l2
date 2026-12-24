/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.quests.Q00161_FruitOfTheMotherTree;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Fruit of the Mother Tree (161)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00161_FruitOfTheMotherTree implements Script {
    // NPCs
    private static final int ANDELLIA = 30362;
    private static final int THALIA = 30371;

    // Items
    private static final int ANDELLRIAS_LETTER = 1036;
    private static final int MOTHERTREE_FRUIT = 1037;

    // Misc
    private static final int MIN_LEVEL = 3;

    private static final int DELIVER_THE_LETTER = 1;
    private static final int BRING_THE_FRUIT = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 161).items(ANDELLRIAS_LETTER, MOTHERTREE_FRUIT);

        quest.start(ANDELLIA)
                .requires(player -> player.getRace() == Race.ELF, "30362-01.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30362-02.htm")
                .offer("30362-03.htm")
                .accept("30362-04.htm", click -> {
                    items.give(click.player(), ANDELLRIAS_LETTER, 1);
                    click.open("30362-04.htm");
                });
        quest.talk(ANDELLIA).atStep(DELIVER_THE_LETTER).open("30362-05.html");
        quest.talk(ANDELLIA).atStep(BRING_THE_FRUIT).run(this::reward);

        quest.talk(THALIA).atStep(DELIVER_THE_LETTER).run(this::handOverTheFruit);
        quest.talk(THALIA).atStep(BRING_THE_FRUIT).open("30371-02.html");
        quest.link(THALIA, "30371-03.html").atStep(BRING_THE_FRUIT).open();
    }

    private void handOverTheFruit(QuestTalk talk) {
        if (!items.has(talk.player(), ANDELLRIAS_LETTER)) {
            talk.openNothingHere();
            return;
        }

        items.takeAll(talk.player(), ANDELLRIAS_LETTER);
        items.give(talk.player(), MOTHERTREE_FRUIT, 1);
        talk.progress().advanceTo(BRING_THE_FRUIT);
        talk.open("30371-01.html");
    }

    private void reward(QuestTalk talk) {
        if (!items.has(talk.player(), MOTHERTREE_FRUIT)) {
            talk.openNothingHere();
            return;
        }

        items.rewardAdena(talk.player(), 1000);
        quests.rewardExperience(talk.player(), 1000, 0);
        talk.progress().finish();
        talk.open("30362-06.html");
    }
}
