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
package app.l2nx.highfive.scripts.quests.Q00284_MuertosFeather;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Muertos Feather (284).
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00284_MuertosFeather implements Script {
    // NPC
    private static final int TREVOR = 32166;

    // Item
    private static final int MUERTOS_FEATHER = 9748;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_FEATHER = Map.of(
            22239, 0.500, // Muertos Guard
            22240, 0.533, // Muertos Scout
            22242, 0.566, // Muertos Warrior
            22243, 0.600, // Muertos Captain
            22245, 0.633, // Muertos Lieutenant
            22246, 0.633); // Muertos Commander

    // Misc
    private static final int MIN_LEVEL = 11;
    private static final int ADENA_FOR_A_FEATHER = 45;
    private static final int NO_LIMIT = 0;

    private static final int COLLECT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 284).items(MUERTOS_FEATHER);

        quest.start(TREVOR)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32166-02.htm")
                .offer("32166-01.htm")
                .accept("32166-03.htm");
        quest.talk(TREVOR).atStep(COLLECT).run(this::askForFeathers);
        quest.link(TREVOR, "32166-08.html").atStep(COLLECT).run(this::buyTheFeathers);
        quest.link(TREVOR, "32166-06.html").atStep(COLLECT).open();
        quest.link(TREVOR, "32166-09.html").atStep(COLLECT).run(this::finish);

        CHANCES_OF_A_FEATHER.forEach((monster, chance) -> quest.kill(monster)
                .atStep(COLLECT)
                .byRandomMember()
                .run(kill -> items.collect(kill.player(), kill.npc(), MUERTOS_FEATHER, 1, NO_LIMIT, chance)));
    }

    private void askForFeathers(QuestTalk talk) {
        talk.open(items.has(talk.player(), MUERTOS_FEATHER) ? "32166-05.html" : "32166-04.html");
    }

    private void buyTheFeathers(QuestClick click) {
        final long feathers = items.count(click.player(), MUERTOS_FEATHER);
        if (feathers == 0) {
            click.open("32166-07.html");
            return;
        }

        items.rewardAdena(click.player(), feathers * ADENA_FOR_A_FEATHER);
        items.takeAll(click.player(), MUERTOS_FEATHER);
        click.open("32166-08.html");
    }

    private void finish(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("32166-09.html");
    }
}
