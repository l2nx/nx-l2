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
package app.l2nx.highfive.scripts.quests.Q00659_IdRatherBeCollectingFairyBreath;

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
 * I'd Rather Be Collecting Fairy Breath (659)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00659_IdRatherBeCollectingFairyBreath implements Script {
    // NPC
    private static final int GALATEA = 30634;

    // Item
    private static final int FAIRY_BREATH = 8286;

    // Misc
    private static final int MIN_LEVEL = 26;
    private static final int NO_LIMIT = 0;

    // Monsters
    private static final Map<Integer, Double> CHANCES = Map.of(
            20078, 0.98, // Whispering Wind
            21023, 0.82, // Sobbing Wind
            21024, 0.86, // Babbling Wind
            21025, 0.90, // Giggling Wind
            21026, 0.96); // Singing Wind

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 659).items(FAIRY_BREATH);

        quest.start(GALATEA)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30634-03.html")
                .offer("30634-01.htm")
                .accept("30634-02.htm");
        quest.talk(GALATEA).atAnyStep().run(this::talkToGalatea);
        quest.link(GALATEA, "REWARD").atAnyStep().run(this::reward);
        quest.link(GALATEA, "30634-07.html").atAnyStep().open();
        quest.link(GALATEA, "30634-08.html").atAnyStep().run(this::quit);

        CHANCES.forEach((monster, chance) ->
                quest.kill(monster).atAnyStep().byRandomMember().run(kill -> collect(kill, chance)));
    }

    private void talkToGalatea(QuestTalk talk) {
        talk.open(items.has(talk.player(), FAIRY_BREATH) ? "30634-04.html" : "30634-09.html");
    }

    private void collect(QuestKill kill, double chance) {
        items.collect(kill.player(), kill.npc(), FAIRY_BREATH, 1, NO_LIMIT, chance);
    }

    private void reward(QuestClick click) {
        final long count = items.count(click.player(), FAIRY_BREATH);
        if (count == 0) {
            click.open("30634-06.html");
            return;
        }

        items.takeAll(click.player(), FAIRY_BREATH);
        items.rewardAdena(click.player(), (count * 50) + (count >= 10 ? 5365 : 0));
        click.open("30634-05.html");
    }

    private void quit(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("30634-08.html");
    }
}
