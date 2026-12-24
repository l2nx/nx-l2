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
package app.l2nx.highfive.scripts.quests.Q00312_TakeAdvantageOfTheCrisis;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Take Advantage of the Crisis! (312)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00312_TakeAdvantageOfTheCrisis implements Script {
    // NPC
    private static final int FILAUR = 30535;

    // Monsters
    private static final Map<Integer, Double> CHANCES = Map.ofEntries(
            Map.entry(22678, 0.291), // Grave Robber Summoner (Lunatic)
            Map.entry(22679, 0.596), // Grave Robber Magician (Lunatic)
            Map.entry(22680, 0.610), // Grave Robber Worker (Lunatic)
            Map.entry(22681, 0.626), // Grave Robber Warrior (Lunatic)
            Map.entry(22682, 0.692), // Grave Robber Warrior of Light (Lunatic)
            Map.entry(22683, 0.650), // Servitor of Darkness
            Map.entry(22684, 0.310), // Servitor of Darkness
            Map.entry(22685, 0.626), // Servitor of Darkness
            Map.entry(22686, 0.626), // Servitor of Darkness
            Map.entry(22687, 0.308), // Phantoms of the Mine
            Map.entry(22688, 0.416), // Evil Spirits of the Mine
            Map.entry(22689, 0.212), // Mine Bug
            Map.entry(22690, 0.748)); // Earthworm's Descendant

    // Item
    private static final int MINERAL_FRAGMENT = 14875;

    // Misc
    private static final int MIN_LEVEL = 80;
    private static final int NO_LIMIT = 0;

    private static final int COLLECT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 312).items(MINERAL_FRAGMENT);

        quest.start(FILAUR)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30535-00.htm")
                .offer("30535-01.htm")
                .pages("30535-02.html", "30535-03.html", "30535-04.html", "30535-05.htm")
                .accept("30535-06.htm");
        quest.talk(FILAUR).atAnyStep().run(this::report);
        quest.link(FILAUR, "30535-09.html", "30535-10.html").atAnyStep().open();
        quest.link(FILAUR, "30535-11.html").atAnyStep().run(click -> {
            click.progress().finishRepeatable();
            click.open("30535-11.html");
        });

        CHANCES.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chance) {
        items.collect(kill.player(), kill.npc(), MINERAL_FRAGMENT, 1, NO_LIMIT, chance);
    }

    private void report(QuestTalk talk) {
        talk.open(items.has(talk.player(), MINERAL_FRAGMENT) ? "30535-08.html" : "30535-07.html");
    }
}
