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
package app.l2nx.highfive.scripts.quests.Q00714_PathToBecomingALordSchuttgart;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00114_ResurrectionOfAnOldManager.Q00114_ResurrectionOfAnOldManager;
import app.l2nx.highfive.scripts.quests.Q00120_PavelsLastResearch.Q00120_PavelsLastResearch;
import app.l2nx.highfive.scripts.quests.Q00121_PavelTheGiant.Q00121_PavelTheGiant;
import app.l2nx.highfive.scripts.quests.lordship.CastleLords;
import lombok.RequiredArgsConstructor;

/**
 * Path to Becoming a Lord - Schuttgart (714)
 * @author Sacrifice
 */
@RequiredArgsConstructor
public final class Q00714_PathToBecomingALordSchuttgart implements Script {
    private static final int SCHUTTGART_CASTLE = 9;

    // NPCs
    private static final int AUGUST = 35555;
    private static final int NEWYEAR = 31961;
    private static final int YASHENI = 31958;

    private static final int[] GOLEMS = {
        22801, // Cruel Pincer Golem
        22802, // Cruel Pincer Golem
        22803, // Cruel Pincer Golem
        22804, // Horrifying Jackhammer Golem
        22805, // Horrifying Jackhammer Golem
        22806, // Horrifying Jackhammer Golem
        22807, // Scout-type Golem No. 28
        22808, // Scout-type Golem No. 2
        22809, // Guard Golem
        22810, // Micro Scout Golem
        22811 // Great Chaos Golem
    };

    private static final int GOLEM_SHARD_PIECE = 17162;
    private static final int SHARDS_NEEDED = 299;

    // Steps
    private static final int WAIT_FOR_AUGUST = 1;
    private static final int MEET_NEWYEAR = 2;
    private static final int EXPLORE_THE_RUINS = 3;
    private static final int MEET_YASHENI = 4;
    private static final int DEFEAT_THE_GOLEMS = 5;
    private static final int REPORT_TO_YASHENI = 6;
    private static final int RETURN_TO_AUGUST = 7;

    private final Quests quests;
    private final Items items;
    private final CastleLords lords;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 714).items(GOLEM_SHARD_PIECE);

        lords.offer(quest, SCHUTTGART_CASTLE, AUGUST).pages("35555-02.html").accept("35555-03.html");
        quest.talk(AUGUST).atStep(WAIT_FOR_AUGUST).run(lords.atCourt(SCHUTTGART_CASTLE, "35555-04.html"));
        quest.link(AUGUST, "35555-05.html").atStep(WAIT_FOR_AUGUST).run(lords.byLord(SCHUTTGART_CASTLE, click -> {
            click.progress().advanceTo(MEET_NEWYEAR);
            click.open("35555-05.html");
        }));
        quest.talk(AUGUST).atStep(MEET_NEWYEAR).run(lords.atCourt(SCHUTTGART_CASTLE, "35555-06.html"));
        quest.talk(AUGUST).atStep(RETURN_TO_AUGUST).run(lords.atCourt(SCHUTTGART_CASTLE, "35555-07.html"));
        quest.link(AUGUST, "35555-08.html")
                .atStep(RETURN_TO_AUGUST)
                .run(lords.crowning(
                        SCHUTTGART_CASTLE,
                        NpcStringId
                                .S1_HAS_BECOME_THE_LORD_OF_THE_TOWN_OF_SCHUTTGART_MAY_THERE_BE_GLORY_IN_THE_TERRITORY_OF_SCHUTTGART,
                        "35555-08.html"));

        quest.talk(NEWYEAR).atStep(MEET_NEWYEAR).run(lords.toLord(SCHUTTGART_CASTLE, "31961-01.html"));
        quest.link(NEWYEAR, "31961-02.html").atStep(MEET_NEWYEAR).open();
        quest.link(NEWYEAR, "31961-03.html").atStep(MEET_NEWYEAR).run(lords.byLord(SCHUTTGART_CASTLE, click -> {
            click.progress().advanceTo(EXPLORE_THE_RUINS);
            click.open("31961-03.html");
        }));
        quest.talk(NEWYEAR).atStep(EXPLORE_THE_RUINS).run(lords.toLord(SCHUTTGART_CASTLE, this::askAboutTheRuins));

        quest.talk(YASHENI).atStep(MEET_YASHENI).run(lords.toLord(SCHUTTGART_CASTLE, "31958-01.html"));
        quest.link(YASHENI, "31958-02.html").atStep(MEET_YASHENI).run(lords.byLord(SCHUTTGART_CASTLE, click -> {
            click.progress().advanceTo(DEFEAT_THE_GOLEMS);
            click.open("31958-02.html");
        }));
        quest.talk(YASHENI).atStep(DEFEAT_THE_GOLEMS).run(lords.toLord(SCHUTTGART_CASTLE, "31958-03.html"));
        quest.talk(YASHENI).atStep(REPORT_TO_YASHENI).run(lords.toLord(SCHUTTGART_CASTLE, this::showTheShards));

        quest.kill(GOLEMS)
                .atStep(DEFEAT_THE_GOLEMS, REPORT_TO_YASHENI)
                .byKiller()
                .run(this::takeAShard);
    }

    private void askAboutTheRuins(QuestTalk talk) {
        final Player lord = talk.player();
        if (!quests.of(lord, Q00121_PavelTheGiant.class).isCompleted()) {
            talk.open("31961-04c.html");
        } else if (!quests.of(lord, Q00114_ResurrectionOfAnOldManager.class).isCompleted()) {
            talk.open("31961-04b.html");
        } else if (!quests.of(lord, Q00120_PavelsLastResearch.class).isCompleted()) {
            talk.open("31961-04a.html");
        } else {
            talk.progress().advanceTo(MEET_YASHENI);
            talk.open("31961-04.html");
        }
    }

    private void takeAShard(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), GOLEM_SHARD_PIECE, 1, SHARDS_NEEDED)
                && kill.progress().isAtStep(DEFEAT_THE_GOLEMS)) {
            kill.progress().advanceQuietlyTo(REPORT_TO_YASHENI);
        }
    }

    private void showTheShards(QuestTalk talk) {
        if (items.count(talk.player(), GOLEM_SHARD_PIECE) < SHARDS_NEEDED) {
            talk.open("31958-03.html");
            return;
        }

        items.takeAll(talk.player(), GOLEM_SHARD_PIECE);
        talk.progress().advanceTo(RETURN_TO_AUGUST);
        talk.open("31958-04.html");
    }
}
