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
package app.l2nx.highfive.scripts.quests.Q00267_WrathOfVerdure;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Wrath of Verdure (267)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00267_WrathOfVerdure implements Script {
    // NPC
    private static final int TREANT_BREMEC = 31853;

    // Item
    private static final int GOBLIN_CLUB = 1335;

    // Monster
    private static final int GOBLIN_RAIDER = 20325;
    private static final double CHANCE = 0.5;

    // Reward
    private static final int SILVERY_LEAF = 1340;
    private static final int CLUBS_FOR_ADENA = 10;

    // Misc
    private static final int MIN_LEVEL = 4;
    private static final int NO_LIMIT = 0;

    private static final int COLLECT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 267).items(GOBLIN_CLUB);

        quest.start(TREANT_BREMEC)
                .requires(player -> player.getRace() == Race.ELF, "31853-01.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31853-02.htm")
                .offer("31853-03.htm")
                .accept("31853-04.htm");
        quest.talk(TREANT_BREMEC).atStep(COLLECT).run(this::exchangeTheClubs);
        quest.link(TREANT_BREMEC, "31853-07.html").atStep(COLLECT).run(this::quit);
        quest.link(TREANT_BREMEC, "31853-08.html").atStep(COLLECT).open();

        quest.kill(GOBLIN_RAIDER).atStep(COLLECT).byKiller().run(this::collect);
    }

    private void collect(QuestKill kill) {
        items.collect(kill.player(), kill.npc(), GOBLIN_CLUB, 1, NO_LIMIT, CHANCE);
    }

    private void exchangeTheClubs(QuestTalk talk) {
        final long clubs = items.count(talk.player(), GOBLIN_CLUB);
        if (clubs == 0) {
            talk.open("31853-05.html");
            return;
        }

        items.reward(talk.player(), SILVERY_LEAF, clubs);
        if (clubs >= CLUBS_FOR_ADENA) {
            items.rewardAdena(talk.player(), 600);
        }
        items.takeAll(talk.player(), GOBLIN_CLUB);
        talk.open("31853-06.html");
    }

    private void quit(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("31853-07.html");
    }
}
