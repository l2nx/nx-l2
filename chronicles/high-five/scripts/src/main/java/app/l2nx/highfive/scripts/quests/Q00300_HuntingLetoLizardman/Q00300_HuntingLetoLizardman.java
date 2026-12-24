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
package app.l2nx.highfive.scripts.quests.Q00300_HuntingLetoLizardman;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Inventory;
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
 * Hunting Leto Lizardman (300)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00300_HuntingLetoLizardman implements Script {
    // NPCs
    private static final int RATH = 30126;

    // Items
    private static final int BRACELET_OF_LIZARDMAN = 7139;
    private static final int ANIMAL_BONE = 1872;
    private static final int ANIMAL_SKIN = 1867;

    // Misc
    private static final int MIN_LEVEL = 34;
    private static final int REQUIRED_BRACELET_COUNT = 60;

    // Monsters
    private static final Map<Integer, Double> MONSTERS = Map.of(
            20577, 0.36, // Leto Lizardman
            20578, 0.39, // Leto Lizardman Archer
            20579, 0.41, // Leto Lizardman Soldier
            20580, 0.79, // Leto Lizardman Warrior
            20582, 0.89); // Leto Lizardman Overlord

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 300).items(BRACELET_OF_LIZARDMAN);

        quest.start(RATH)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30126-02.htm")
                .offer("30126-01.htm")
                .accept("30126-03.htm");
        quest.talk(RATH).atStep(COLLECT).open("30126-04.html");
        quest.talk(RATH).atStep(RETURN).run(this::report);
        quest.link(RATH, "30126-06.html").atStep(COLLECT, RETURN).run(this::reward);

        MONSTERS.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), BRACELET_OF_LIZARDMAN, 1, REQUIRED_BRACELET_COUNT, chance)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void report(QuestTalk talk) {
        if (items.count(talk.player(), BRACELET_OF_LIZARDMAN) < REQUIRED_BRACELET_COUNT) {
            talk.openNothingHere();
            return;
        }

        talk.open("30126-05.html");
    }

    private void reward(QuestClick click) {
        if (items.count(click.player(), BRACELET_OF_LIZARDMAN) < REQUIRED_BRACELET_COUNT) {
            click.open("30126-07.html");
            return;
        }

        final int draw = ClockBridge.random().nextInt(1000);
        if (draw < 500) {
            items.give(click.player(), Inventory.ADENA_ID, 30000);
        } else if (draw < 750) {
            items.give(click.player(), ANIMAL_SKIN, 50);
        } else {
            items.give(click.player(), ANIMAL_BONE, 50);
        }
        click.progress().finishRepeatable();
        click.open("30126-06.html");
    }
}
