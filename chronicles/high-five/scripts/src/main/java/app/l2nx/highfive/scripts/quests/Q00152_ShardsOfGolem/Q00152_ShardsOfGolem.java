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
package app.l2nx.highfive.scripts.quests.Q00152_ShardsOfGolem;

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
 * Shards of Golem (152)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00152_ShardsOfGolem implements Script {
    // NPCs
    private static final int HARRYS = 30035;
    private static final int ALTRAN = 30283;

    // Monster
    private static final int STONE_GOLEM = 20016;

    // Items
    private static final int WOODEN_BREASTPLATE = 23;
    private static final int HARRYS_1ST_RECIEPT = 1008;
    private static final int HARRYS_2ND_RECIEPT = 1009;
    private static final int GOLEM_SHARD = 1010;
    private static final int TOOL_BOX = 1011;

    // Misc
    private static final int MIN_LEVEL = 10;
    private static final int SHARDS = 5;
    private static final double CHANCE = 0.3;

    private static final int SHOW_THE_RECEIPT = 1;
    private static final int COLLECT = 2;
    private static final int RETURN_TO_ALTRAN = 3;
    private static final int BRING_THE_TOOLS = 4;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 152).items(HARRYS_1ST_RECIEPT, HARRYS_2ND_RECIEPT, GOLEM_SHARD, TOOL_BOX);

        quest.start(HARRYS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30035-01.htm")
                .offer("30035-02.htm")
                .accept("30035-03.htm", this::handOverTheReceipt);
        quest.talk(HARRYS).atStep(SHOW_THE_RECEIPT).run(this::hurryToAltran);
        quest.talk(HARRYS).atStep(COLLECT, RETURN_TO_ALTRAN).run(this::waitForTheTools);
        quest.talk(HARRYS).atStep(BRING_THE_TOOLS).run(this::reward);

        quest.talk(ALTRAN).atStep(SHOW_THE_RECEIPT).run(this::readTheReceipt);
        quest.talk(ALTRAN).atStep(COLLECT).run(this::askForShards);
        quest.talk(ALTRAN).atStep(RETURN_TO_ALTRAN).run(this::makeTheTools);
        quest.talk(ALTRAN).atStep(BRING_THE_TOOLS).run(this::sendBack);
        quest.link(ALTRAN, "30283-02.html").atStep(SHOW_THE_RECEIPT).run(this::takeTheReceipt);

        // Also at the next step: Altran asks for five fragments.
        quest.kill(STONE_GOLEM).atStep(COLLECT, RETURN_TO_ALTRAN).byKiller().run(this::collect);
    }

    private void handOverTheReceipt(QuestClick click) {
        items.give(click.player(), HARRYS_1ST_RECIEPT, 1);
        click.open("30035-03.htm");
    }

    private void hurryToAltran(QuestTalk talk) {
        if (items.has(talk.player(), HARRYS_1ST_RECIEPT)) {
            talk.open("30035-04a.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void waitForTheTools(QuestTalk talk) {
        if (items.has(talk.player(), HARRYS_2ND_RECIEPT)) {
            talk.open("30035-04.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void readTheReceipt(QuestTalk talk) {
        if (items.has(talk.player(), HARRYS_1ST_RECIEPT)) {
            talk.open("30283-01.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void takeTheReceipt(QuestClick click) {
        if (items.has(click.player(), HARRYS_1ST_RECIEPT)) {
            items.takeAll(click.player(), HARRYS_1ST_RECIEPT);
            items.give(click.player(), HARRYS_2ND_RECIEPT, 1);
            click.progress().advanceTo(COLLECT);
            click.open("30283-02.html");
        }
    }

    private void collect(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), GOLEM_SHARD, 1, SHARDS, CHANCE)) {
            kill.progress().advanceQuietlyTo(RETURN_TO_ALTRAN);
        }
    }

    private void askForShards(QuestTalk talk) {
        if (items.has(talk.player(), HARRYS_2ND_RECIEPT)) {
            talk.open("30283-03.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void makeTheTools(QuestTalk talk) {
        if (items.count(talk.player(), GOLEM_SHARD) < SHARDS) {
            askForShards(talk);
        } else if (items.has(talk.player(), HARRYS_2ND_RECIEPT)) {
            items.takeAll(talk.player(), GOLEM_SHARD);
            items.give(talk.player(), TOOL_BOX, 1);
            talk.progress().advanceTo(BRING_THE_TOOLS);
            talk.open("30283-04.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void sendBack(QuestTalk talk) {
        if (items.hasAll(talk.player(), HARRYS_2ND_RECIEPT, TOOL_BOX)) {
            talk.open("30283-05.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void reward(QuestTalk talk) {
        if (!items.hasAll(talk.player(), HARRYS_2ND_RECIEPT, TOOL_BOX)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), WOODEN_BREASTPLATE, 1);
        quests.rewardExperience(talk.player(), 5000, 0);
        talk.progress().finish();
        talk.open("30035-05.html");
    }
}
