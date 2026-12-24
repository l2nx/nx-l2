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
package app.l2nx.highfive.scripts.quests.Q00618_IntoTheFlame;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Into The Flame (618)
 * @author St3eT
 */
@RequiredArgsConstructor
public final class Q00618_IntoTheFlame implements Script {
    // NPCs
    private static final int KLEIN = 31540;
    private static final int HILDA = 31271;

    // Monsters
    private static final Map<Integer, Double> CHANCES = Map.of(
            21274, 0.63, 21276, 0.63, 21282, 0.67, 21283, 0.67, 21284, 0.67, 21290, 0.71, 21291, 0.71, 21292, 0.71);

    // Items
    private static final int VACUALITE_ORE = 7265;
    private static final int VACUALITE = 7266;
    private static final int VACUALITE_FLOATING_STONE = 7267;

    // Misc
    private static final int MIN_LEVEL = 60;
    private static final int REQUIRED_COUNT = 50;

    private static final int MEET_HILDA = 1;
    private static final int COLLECT = 2;
    private static final int BRING_THE_ORE = 3;
    private static final int RETURN = 4;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 618).items(VACUALITE_ORE, VACUALITE);

        quest.start(KLEIN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31540-01.html")
                .offer("31540-02.htm")
                .accept("31540-03.htm");
        quest.talk(KLEIN).atStep(MEET_HILDA, COLLECT, BRING_THE_ORE).open("31540-03.htm");
        quest.talk(KLEIN).atStep(RETURN).open("31540-04.html");
        quest.talk(HILDA).atStep(MEET_HILDA).open("31271-01.html");
        quest.talk(HILDA).atStep(COLLECT).open("31271-03.html");
        quest.talk(HILDA).atStep(BRING_THE_ORE).open("31271-04.html");
        quest.talk(HILDA).atStep(RETURN).open("31271-06.html");

        quest.link(HILDA, "31271-02.html").atStep(MEET_HILDA).run(this::sendHunting);
        quest.link(HILDA, "31271-05.html").atStep(BRING_THE_ORE).run(this::makeVacualite);
        quest.link(KLEIN, "31540-05.html").atStep(RETURN).run(this::reward);

        // Hilda sends who has too little ore back to the hunt, so it goes on until the ore is handed over.
        CHANCES.forEach((monster, chance) -> quest.kill(monster)
                .atStep(COLLECT, BRING_THE_ORE)
                .byRandomMember(this::needsOre)
                .run(kill -> collect(kill, chance)));
    }

    private void sendHunting(QuestClick click) {
        click.progress().advanceTo(COLLECT);
        click.open("31271-02.html");
    }

    private void collect(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), VACUALITE_ORE, 1, REQUIRED_COUNT, chance)) {
            kill.progress().advanceQuietlyTo(BRING_THE_ORE);
        }
    }

    private boolean needsOre(Player player) {
        return items.count(player, VACUALITE_ORE) < REQUIRED_COUNT;
    }

    private void makeVacualite(QuestClick click) {
        if (needsOre(click.player())) {
            click.open("31271-03.html");
            return;
        }

        items.takeAll(click.player(), VACUALITE_ORE);
        items.give(click.player(), VACUALITE, 1);
        click.progress().advanceTo(RETURN);
        click.open("31271-05.html");
    }

    private void reward(QuestClick click) {
        if (!items.has(click.player(), VACUALITE)) {
            click.open("31540-03.htm");
            return;
        }

        items.give(click.player(), VACUALITE_FLOATING_STONE, 1);
        click.progress().finishRepeatable();
        click.open("31540-05.html");
    }
}
