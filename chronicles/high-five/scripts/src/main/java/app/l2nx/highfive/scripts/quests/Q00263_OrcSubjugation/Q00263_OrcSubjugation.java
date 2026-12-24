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
package app.l2nx.highfive.scripts.quests.Q00263_OrcSubjugation;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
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
 * Orc Subjugation (263)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00263_OrcSubjugation implements Script {
    // NPCs
    private static final int KAYLEEN = 30346;

    // Items
    private static final int ORC_AMULET = 1116;
    private static final int ORC_NECKLACE = 1117;

    // Misc
    private static final int MIN_LEVEL = 8;
    private static final int NO_LIMIT = 0;
    private static final double CHANCE = 0.5;
    private static final int TROPHIES_FOR_BONUS = 10;

    // Monsters
    private static final Map<Integer, Integer> MONSTERS = Map.of(
            20385, ORC_AMULET, // Balor Orc Archer
            20386, ORC_NECKLACE, // Balor Orc Fighter
            20387, ORC_NECKLACE, // Balor Orc Fighter Leader
            20388, ORC_NECKLACE); // Balor Orc Lieutenant

    private static final int HUNT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 263).items(ORC_AMULET, ORC_NECKLACE);

        quest.start(KAYLEEN)
                .requires(player -> player.getRace() == Race.DARK_ELF, "30346-01.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30346-02.htm")
                .offer("30346-03.htm")
                .accept("30346-04.htm");
        quest.talk(KAYLEEN).atStep(HUNT).run(this::reward);
        quest.link(KAYLEEN, "30346-07.html").atStep(HUNT).run(this::quit);
        quest.link(KAYLEEN, "30346-08.html").atStep(HUNT).open();

        MONSTERS.forEach((monster, trophy) -> quest.kill(monster)
                .atStep(HUNT)
                .byKiller()
                .run(kill -> items.collect(kill.player(), kill.npc(), trophy, 1, NO_LIMIT, CHANCE)));
    }

    private void reward(QuestTalk talk) {
        final long amulets = items.count(talk.player(), ORC_AMULET);
        final long necklaces = items.count(talk.player(), ORC_NECKLACE);
        if ((amulets + necklaces) == 0) {
            talk.open("30346-05.html");
            return;
        }

        final int bonus = (amulets + necklaces) >= TROPHIES_FOR_BONUS ? 1100 : 0;
        items.rewardAdena(talk.player(), (amulets * 20) + (necklaces * 30) + bonus);
        items.takeAll(talk.player(), ORC_AMULET, ORC_NECKLACE);
        talk.open("30346-06.html");
    }

    private void quit(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("30346-07.html");
    }
}
