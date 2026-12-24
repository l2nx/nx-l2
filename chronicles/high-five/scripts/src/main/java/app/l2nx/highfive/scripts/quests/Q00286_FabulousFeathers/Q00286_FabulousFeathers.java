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
package app.l2nx.highfive.scripts.quests.Q00286_FabulousFeathers;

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
 * Fabulous Feathers (286).
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00286_FabulousFeathers implements Script {
    // NPC
    private static final int ERINU = 32164;

    // Item
    private static final int COMMANDERS_FEATHER = 9746;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_FEATHER = Map.of(
            22251, 0.748, // Shady Muertos Captain
            22253, 0.772, // Shady Muertos Warrior
            22254, 0.772, // Shady Muertos Archer
            22255, 0.796, // Shady Muertos Commander
            22256, 0.952); // Shady Muertos Wizard

    // Misc
    private static final int MIN_LEVEL = 17;
    private static final int FEATHERS = 80;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 286).items(COMMANDERS_FEATHER);

        quest.start(ERINU)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32164-02.htm")
                .offer("32164-01.htm")
                .accept("32164-03.htm");
        quest.talk(ERINU).atStep(COLLECT).open("32164-05.html");
        quest.talk(ERINU).atStep(RETURN).run(this::askForTheFeathers);
        quest.link(ERINU, "32164-06.html").atStep(COLLECT, RETURN).run(this::reward);

        CHANCES_OF_A_FEATHER.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), COMMANDERS_FEATHER, 1, FEATHERS, chance)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void askForTheFeathers(QuestTalk talk) {
        talk.open(items.count(talk.player(), COMMANDERS_FEATHER) >= FEATHERS ? "32164-04.html" : "32164-05.html");
    }

    private void reward(QuestClick click) {
        if (!click.progress().isAtStep(RETURN) || !items.take(click.player(), COMMANDERS_FEATHER, FEATHERS)) {
            click.open("32164-07.html");
            return;
        }

        items.rewardAdena(click.player(), 4160);
        click.progress().finishRepeatable();
        click.open("32164-06.html");
    }
}
