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
package app.l2nx.highfive.scripts.quests.Q00710_PathToBecomingALordGiran;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.lordship.CastleLords;
import lombok.RequiredArgsConstructor;

/**
 * Path to Becoming a Lord - Giran (710)
 * @author Sacrifice
 */
@RequiredArgsConstructor
public final class Q00710_PathToBecomingALordGiran implements Script {
    private static final int GIRAN_CASTLE = 3;

    // NPCs
    private static final int SAUL = 35184;
    private static final int GESTO = 30511;
    private static final int FELTON = 30879;
    private static final int CARGO_BOX = 32243;

    private static final int[] PIRATES = {
        20832, // Zaken's Pikeman
        20833, // Zaken's Archer
        20835, // Zaken's Seer
        21602, // Zaken's Pikeman
        21603, // Zaken's Pikeman
        21604, // Zaken's Elite Pikeman
        21605, // Zaken's Archer
        21606, // Zaken's Archer
        21607, // Zaken's Elite Archer
        21608, // Zaken's Watchman
        21609 // Zaken's Watchman
    };

    // Items
    private static final int FREIGHT_CHESTS_SEAL = 13014;
    private static final int GESTOS_BOX = 13013;
    private static final int BOXES_NEEDED = 300;

    // Steps; the client knows a sixth one, to which nothing leads.
    private static final int WAIT_FOR_SAUL = 1;
    private static final int MEET_GESTO = 2;
    private static final int GO_TO_THE_HARBOR = 3;
    private static final int SEARCH_THE_ISLE = 4;
    private static final int BRING_THE_SEAL = 5;
    private static final int SWEEP_THE_PIRATES = 7;
    private static final int BRING_THE_BOXES = 8;
    private static final int RETURN_TO_SAUL = 9;

    private final Quests quests;
    private final Items items;
    private final CastleLords lords;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 710).items(FREIGHT_CHESTS_SEAL, GESTOS_BOX);

        lords.offer(quest, GIRAN_CASTLE, SAUL).pages("35184-02.html").accept("35184-03.html");
        quest.talk(SAUL).atStep(WAIT_FOR_SAUL).run(lords.atCourt(GIRAN_CASTLE, talk -> {
            talk.progress().advanceTo(MEET_GESTO);
            talk.open("35184-04.html");
        }));
        quest.talk(SAUL).atStep(MEET_GESTO).run(lords.atCourt(GIRAN_CASTLE, "35184-05.html"));
        quest.talk(SAUL).atStep(RETURN_TO_SAUL).run(lords.atCourt(GIRAN_CASTLE, "35184-06.html"));
        quest.link(SAUL, "35184-07.html")
                .atStep(RETURN_TO_SAUL)
                .run(lords.crowning(
                        GIRAN_CASTLE,
                        NpcStringId
                                .S1_HAS_BECOME_THE_LORD_OF_THE_TOWN_OF_GIRAN_MAY_THERE_BE_GLORY_IN_THE_TERRITORY_OF_GIRAN,
                        "35184-07.html"));

        registerGesto(quest);

        quest.talk(FELTON).atStep(GO_TO_THE_HARBOR).run(lords.toLord(GIRAN_CASTLE, "30879-01.html"));
        quest.link(FELTON, "30879-02.html").atStep(GO_TO_THE_HARBOR).run(lords.byLord(GIRAN_CASTLE, click -> {
            click.progress().advanceTo(SEARCH_THE_ISLE);
            click.open("30879-02.html");
        }));
        quest.talk(FELTON).atStep(SEARCH_THE_ISLE).run(lords.toLord(GIRAN_CASTLE, "30879-03.html"));

        quest.talk(CARGO_BOX).atStep(SEARCH_THE_ISLE).run(lords.toLord(GIRAN_CASTLE, talk -> {
            takeOffTheSeal(talk);
            talk.progress().advanceTo(BRING_THE_SEAL);
            talk.open("32243-01.html");
        }));
        quest.talk(CARGO_BOX).atStep(BRING_THE_SEAL).run(lords.toLord(GIRAN_CASTLE, talk -> {
            takeOffTheSeal(talk);
            talk.open("32243-02.html");
        }));

        quest.kill(PIRATES)
                .atStep(SWEEP_THE_PIRATES, BRING_THE_BOXES)
                .byKiller()
                .run(this::findABox);
    }

    private void registerGesto(QuestRegistration quest) {
        quest.talk(GESTO).atStep(MEET_GESTO).run(lords.toLord(GIRAN_CASTLE, "30511-01.html"));
        quest.link(GESTO, "30511-02.html").atStep(MEET_GESTO).open();
        quest.link(GESTO, "30511-03.html").atStep(MEET_GESTO).run(lords.byLord(GIRAN_CASTLE, click -> {
            click.progress().advanceTo(GO_TO_THE_HARBOR);
            click.open("30511-03.html");
        }));
        quest.talk(GESTO).atStep(GO_TO_THE_HARBOR, SEARCH_THE_ISLE).run(lords.toLord(GIRAN_CASTLE, "30511-04.html"));
        quest.talk(GESTO).atStep(BRING_THE_SEAL).run(lords.toLord(GIRAN_CASTLE, this::showTheSeal));
        quest.talk(GESTO).atStep(SWEEP_THE_PIRATES).run(lords.toLord(GIRAN_CASTLE, "30511-06.html"));
        quest.talk(GESTO).atStep(BRING_THE_BOXES).run(lords.toLord(GIRAN_CASTLE, this::returnTheBoxes));
        quest.talk(GESTO).atStep(RETURN_TO_SAUL).run(lords.toLord(GIRAN_CASTLE, "30511-07.html"));
    }

    private void takeOffTheSeal(QuestTalk talk) {
        if (!items.owns(talk.player(), FREIGHT_CHESTS_SEAL)) {
            items.give(talk.player(), FREIGHT_CHESTS_SEAL, 1);
        }
    }

    private void showTheSeal(QuestTalk talk) {
        if (!items.has(talk.player(), FREIGHT_CHESTS_SEAL)) {
            talk.open("30511-04.html");
            return;
        }

        items.takeAll(talk.player(), FREIGHT_CHESTS_SEAL);
        talk.progress().advanceTo(SWEEP_THE_PIRATES);
        talk.open("30511-05.html");
    }

    private void findABox(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), GESTOS_BOX, 1, BOXES_NEEDED)
                && kill.progress().isAtStep(SWEEP_THE_PIRATES)) {
            kill.progress().advanceQuietlyTo(BRING_THE_BOXES);
        }
    }

    private void returnTheBoxes(QuestTalk talk) {
        if (items.count(talk.player(), GESTOS_BOX) < BOXES_NEEDED) {
            talk.open("30511-06.html");
            return;
        }

        items.takeAll(talk.player(), GESTOS_BOX);
        talk.progress().advanceTo(RETURN_TO_SAUL);
        talk.open("30511-07.html");
    }
}
