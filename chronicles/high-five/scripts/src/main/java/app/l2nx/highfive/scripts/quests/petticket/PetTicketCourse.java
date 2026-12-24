/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.quests.petticket;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course the errands for a pet ticket take: a tool, the pieces of a map, and the map to a helper. */
@Component
@RequiredArgsConstructor
public class PetTicketCourse {
    private static final int PIECES = 30;

    private static final int BRING_THE_TOOL = 1;
    private static final int COLLECT = 2;
    private static final int BRING_THE_PIECES = 3;
    private static final int CARRY_THE_MAP = 4;
    private static final int RETURN = 5;

    private final Quests quests;
    private final Items items;

    public void register(ScriptRegistration on, PetTicketErrand errand) {
        final QuestRegistration quest = quests.define(on, errand.questId()).items(errand.map(), errand.mapPiece());

        quest.start(errand.npc())
                .requires(player -> player.getLevel() >= errand.minLevel(), errand.page("-00a.html"))
                .offer(errand.page("-00.htm"))
                .accept(errand.page("-01.htm"));
        quest.talk(errand.npc()).atStep(BRING_THE_TOOL).run(talk -> askForTheTool(talk, errand));
        quest.talk(errand.npc()).atStep(COLLECT).open(errand.page("-04.html"));
        quest.talk(errand.npc()).atStep(BRING_THE_PIECES).open(errand.page("-05.html"));
        quest.talk(errand.npc()).atStep(CARRY_THE_MAP).open(errand.page("-07.html"));
        quest.talk(errand.npc()).atStep(RETURN).open(errand.page("-08.html"));
        quest.talk(errand.helper()).atStep(CARRY_THE_MAP).open(errand.helperPage("-01.html"));
        quest.talk(errand.helper()).atStep(RETURN).open(errand.helperPage("-03.html"));

        quest.link(errand.npc(), errand.page("-03.html"))
                .atStep(BRING_THE_TOOL)
                .run(click -> takeTheTool(click, errand));
        quest.link(errand.npc(), errand.page("-06.html"))
                .atStep(BRING_THE_PIECES)
                .run(click -> assembleTheMap(click, errand));
        quest.link(errand.helper(), errand.helperPage("-02.html"))
                .atStep(CARRY_THE_MAP)
                .run(click -> takeTheMap(click, errand));
        quest.link(errand.npc(), errand.page("-09.html")).atStep(RETURN).run(click -> reward(click, errand));

        // Also at the next step: the trader takes no fewer pieces than all of them.
        quest.kill(errand.monsters().stream().mapToInt(Integer::intValue).toArray())
                .atStep(COLLECT, BRING_THE_PIECES)
                .byKiller()
                .run(kill -> collect(kill, errand));
    }

    private void askForTheTool(QuestTalk talk, PetTicketErrand errand) {
        talk.open(errand.page(items.has(talk.player(), errand.tool()) ? "-02.html" : "-02a.html"));
    }

    private void takeTheTool(QuestClick click, PetTicketErrand errand) {
        if (items.take(click.player(), errand.tool(), 1)) {
            click.progress().advanceTo(COLLECT);
            click.open(errand.page("-03.html"));
        } else if (errand.noToolPage() != null) {
            click.open(errand.noToolPage());
        } else {
            click.openNothingHere();
        }
    }

    private void collect(QuestKill kill, PetTicketErrand errand) {
        if (items.collect(kill.player(), kill.npc(), errand.mapPiece(), 1, PIECES)) {
            kill.progress().advanceQuietlyTo(BRING_THE_PIECES);
        }
    }

    private void assembleTheMap(QuestClick click, PetTicketErrand errand) {
        if (items.count(click.player(), errand.mapPiece()) < PIECES) {
            click.open(errand.page("-06a.html"));
            return;
        }

        items.takeAll(click.player(), errand.mapPiece());
        items.give(click.player(), errand.map(), 1);
        click.progress().advanceTo(CARRY_THE_MAP);
        click.open(errand.page("-06.html"));
    }

    private void takeTheMap(QuestClick click, PetTicketErrand errand) {
        if (!items.has(click.player(), errand.map())) {
            click.open(errand.helperPage("-02a.html"));
            return;
        }

        items.takeAll(click.player(), errand.map());
        click.progress().advanceTo(RETURN);
        click.open(errand.helperPage("-02.html"));
    }

    private void reward(QuestClick click, PetTicketErrand errand) {
        items.give(click.player(), errand.ticket(), 1);
        click.progress().finish();
        click.open(errand.page("-09.html"));
    }
}
