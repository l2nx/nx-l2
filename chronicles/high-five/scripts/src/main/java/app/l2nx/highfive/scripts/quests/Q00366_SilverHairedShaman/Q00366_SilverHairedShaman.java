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
package app.l2nx.highfive.scripts.quests.Q00366_SilverHairedShaman;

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
 * Silver Haired Shaman (366)
 * @author Adry_85, jurchiks
 */
@RequiredArgsConstructor
public final class Q00366_SilverHairedShaman implements Script {
    // NPC
    private static final int DIETER = 30111;

    // Item
    private static final int SAIRONS_SILVER_HAIR = 5874;

    // Misc
    private static final int MIN_LEVEL = 48;
    private static final int NO_LIMIT = 0;
    private static final long PRICE_OF_A_HAIR = 500;
    private static final long BONUS = 29000;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_HAIR = Map.of(
            20986, 0.80, // saitnn
            20987, 0.73, // saitnn_doll
            20988, 0.80); // saitnn_puppet

    private static final int COLLECT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 366).items(SAIRONS_SILVER_HAIR);

        quest.start(DIETER)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30111-03.html")
                .offer("30111-01.htm")
                .accept("30111-02.htm");
        quest.talk(DIETER).atStep(COLLECT).run(this::buy);
        quest.link(DIETER, "30111-05.html").atStep(COLLECT).run(this::leave);
        quest.link(DIETER, "30111-06.html").atStep(COLLECT).open();

        CHANCES_OF_A_HAIR.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, chance)));
    }

    private void buy(QuestTalk talk) {
        final long hairs = items.count(talk.player(), SAIRONS_SILVER_HAIR);
        if (hairs == 0) {
            talk.open("30111-07.html");
            return;
        }

        items.rewardAdena(talk.player(), (hairs * PRICE_OF_A_HAIR) + BONUS);
        items.takeAll(talk.player(), SAIRONS_SILVER_HAIR);
        talk.open("30111-04.html");
    }

    private void leave(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("30111-05.html");
    }

    private void collect(QuestKill kill, double chance) {
        items.collect(kill.player(), kill.npc(), SAIRONS_SILVER_HAIR, 1, NO_LIMIT, chance);
    }
}
