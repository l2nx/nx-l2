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
package app.l2nx.highfive.scripts.quests.Q00359_ForASleeplessDeadman;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00713_PathToBecomingALordAden.Q00713_PathToBecomingALordAden;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * For a Sleepless Deadman (359)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00359_ForASleeplessDeadman implements Script {
    // NPC
    private static final int ORVEN = 30857;

    // Item
    private static final int REMAINS_OF_ADEN_RESIDENTS = 5869;

    // Misc
    private static final int MIN_LEVEL = 60;
    private static final int REMAINS_COUNT = 60;

    // Rewards
    private static final int[] REWARDS = {
        5494, // Sealed Dark Crystal Shield Fragment
        5495, // Sealed Shield of Nightmare Fragment
        6341, // Sealed Phoenix Earring Gemstone
        6342, // Sealed Majestic Earring Gemstone
        6343, // Sealed Phoenix Necklace Beads
        6344, // Sealed Majestic Necklace Beads
        6345, // Sealed Phoenix Ring Gemstone
        6346, // Sealed Majestic Ring Gemstone
    };

    // Mobs
    private static final Map<Integer, Double> CHANCES = Map.of(
            21006, 0.365, // doom_servant
            21007, 0.392, // doom_guard
            21008, 0.503); // doom_archer

    private static final int COLLECT = 1;
    private static final int RETURN = 2;
    private static final int PRAY = 3;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 359).items(REMAINS_OF_ADEN_RESIDENTS);

        quest.start(ORVEN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30857-06.html")
                .offer("30857-01.htm")
                .pages("30857-02.htm", "30857-03.htm", "30857-04.htm")
                .accept("30857-05.htm");
        quest.talk(ORVEN).atStep(COLLECT, RETURN).run(this::handIn);
        quest.talk(ORVEN).atStep(PRAY).open("30857-09.html");
        quest.link(ORVEN, "30857-10.html").atStep(PRAY).run(click -> {
            items.reward(click.player(), REWARDS[ClockBridge.random().nextInt(REWARDS.length)], 4);
            Q00713_PathToBecomingALordAden.countFollower(quests, click.player());
            click.progress().finishRepeatable();
            click.open("30857-10.html");
        });

        CHANCES.forEach((monster, chance) -> quest.kill(monster)
                .atStep(COLLECT, RETURN)
                .byRandomMember(player -> items.count(player, REMAINS_OF_ADEN_RESIDENTS) < REMAINS_COUNT)
                .run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), REMAINS_OF_ADEN_RESIDENTS, 1, REMAINS_COUNT, chance)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void handIn(QuestTalk talk) {
        if (items.count(talk.player(), REMAINS_OF_ADEN_RESIDENTS) < REMAINS_COUNT) {
            talk.open("30857-07.html");
            return;
        }

        items.takeAll(talk.player(), REMAINS_OF_ADEN_RESIDENTS);
        talk.progress().advanceTo(PRAY);
        talk.open("30857-08.html");
    }
}
