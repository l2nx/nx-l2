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
package app.l2nx.highfive.scripts.quests.Q00626_ADarkTwilight;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;

/**
 * A Dark Twilight (626)<br>
 * Original Jython script by disKret.
 * @author Citizen
 */
@RequiredArgsConstructor
public final class Q00626_ADarkTwilight implements Script {
    // NPCs
    private static final int HIERARCH = 31517;

    // Items
    private static final int BLOOD_OF_SAINT = 7169;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_BLOOD = Map.ofEntries(
            Map.entry(21520, 0.641), // Eye of Splendor
            Map.entry(21523, 0.648), // Flash of Splendor
            Map.entry(21524, 0.692), // Blade of Splendor
            Map.entry(21525, 0.71), // Blade of Splendor
            Map.entry(21526, 0.772), // Wisdom of Splendor
            Map.entry(21529, 0.639), // Soul of Splendor
            Map.entry(21530, 0.683), // Victory of Splendor
            Map.entry(21531, 0.767), // Punishment of Splendor
            Map.entry(21532, 0.795), // Shout of Splendor
            Map.entry(21535, 0.802), // Signet of Splendor
            Map.entry(21536, 0.774), // Crown of Splendor
            Map.entry(21539, 0.848), // Wailing of Splendor
            Map.entry(21540, 0.88), // Wailing of Splendor
            Map.entry(21658, 0.79)); // Punishment of Splendor

    // Misc
    private static final int MIN_LEVEL = 60;
    private static final int BLOOD_REQUIRED = 300;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 626).items(BLOOD_OF_SAINT);

        quest.start(HIERARCH)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31517-00.htm")
                .offer("31517-01.htm")
                .accept("31517-02.htm");
        quest.talk(HIERARCH).atStep(COLLECT).open("31517-03.html");
        quest.talk(HIERARCH).atStep(RETURN).open("31517-04.html");
        quest.link(HIERARCH, "31517-05.html").atStep(RETURN).open();
        quest.link(HIERARCH, "Exp")
                .atStep(RETURN)
                .run(click -> reward(click, done -> quests.rewardExperience(done.player(), 162773, 12500)));
        quest.link(HIERARCH, "Adena")
                .atStep(RETURN)
                .run(click -> reward(click, done -> items.rewardAdena(done.player(), 100000)));

        CHANCES_OF_BLOOD.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), BLOOD_OF_SAINT, 1, BLOOD_REQUIRED, chance)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestClick click, Consumer<QuestClick> payment) {
        if (items.count(click.player(), BLOOD_OF_SAINT) < BLOOD_REQUIRED) {
            click.open("31517-06.html");
            return;
        }

        payment.accept(click);
        click.progress().finishRepeatable();
        click.open("31517-07.html");
    }
}
