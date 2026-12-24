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
package app.l2nx.highfive.scripts.quests.Q00902_ReclaimOurEra;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Reclaim Our Era (902)
 * @author netvirus
 */
@RequiredArgsConstructor
public final class Q00902_ReclaimOurEra implements Script {
    // NPC
    private static final int MATHIAS = 31340;

    // Monsters
    private static final int[] KETRA_AND_VARKA_LEADERS = {
        25309, // Varka's Hero Shadith
        25312, // Varka's Commander Mos
        25315, // Varka's Chief Horus
        25299, // Ketra's Hero Hekaton
        25302, // Ketra's Commander Tayr
        25305, // Ketra's Chief Brakki
    };
    private static final int[] STAKATO_CHIEFS = {25667, 25668, 25669, 25670};
    private static final int ANAIS = 25701;

    // Items
    private static final int SHATTERED_BONES = 21997;
    private static final int CANNIBALISTIC_STAKATO_LDR_CLAW = 21998;
    private static final int ANAIS_SCROLL = 21999;
    private static final int PROOF_OF_CHALLENGE = 21750;

    // Misc
    private static final int MIN_LEVEL = 80;

    private static final int SELECT_A_TASK = 1;
    private static final int HUNT_KETRA_AND_VARKA = 2;
    private static final int HUNT_THE_STAKATO_CHIEF = 3;
    private static final int HUNT_ANAIS = 4;
    private static final int TASK_COMPLETE = 5;

    /** The step of the task that is done, for the payment. */
    private static final QuestCounter DONE = QuestCounter.named("done");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 902).items(SHATTERED_BONES, CANNIBALISTIC_STAKATO_LDR_CLAW, ANAIS_SCROLL);

        quest.start(MATHIAS)
                .daily("31340-02.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31340-03.htm")
                .offer("31340-01.htm")
                .pages("31340-04.htm")
                .accept("31340-05.html");
        quest.link(MATHIAS, "31340-10.html").atStep(SELECT_A_TASK).open();
        quest.link(MATHIAS, "31340-06.html")
                .atStep(SELECT_A_TASK)
                .run(click -> choose(click, HUNT_KETRA_AND_VARKA, "31340-06.html"));
        quest.link(MATHIAS, "31340-07.html")
                .atStep(SELECT_A_TASK)
                .run(click -> choose(click, HUNT_THE_STAKATO_CHIEF, "31340-07.html"));
        quest.link(MATHIAS, "31340-08.html")
                .atStep(SELECT_A_TASK)
                .run(click -> choose(click, HUNT_ANAIS, "31340-08.html"));
        quest.talk(MATHIAS).atStep(SELECT_A_TASK).open("31340-09.html");
        quest.talk(MATHIAS).atStep(HUNT_KETRA_AND_VARKA).open("31340-11.html");
        quest.talk(MATHIAS).atStep(HUNT_THE_STAKATO_CHIEF).open("31340-12.html");
        quest.talk(MATHIAS).atStep(HUNT_ANAIS).open("31340-13.html");
        quest.talk(MATHIAS).atStep(TASK_COMPLETE).run(this::reward);

        hunt(quest, HUNT_KETRA_AND_VARKA, SHATTERED_BONES, KETRA_AND_VARKA_LEADERS);
        hunt(quest, HUNT_THE_STAKATO_CHIEF, CANNIBALISTIC_STAKATO_LDR_CLAW, STAKATO_CHIEFS);
        hunt(quest, HUNT_ANAIS, ANAIS_SCROLL, ANAIS);
    }

    /** In a party it counts for those who have chosen this task. */
    private void hunt(QuestRegistration quest, int task, int proof, int... targets) {
        quest.kill(targets).atStep(task).byEveryMember().run(kill -> {
            items.give(kill.player(), proof, 1);
            kill.progress().set(DONE, task);
            kill.progress().advanceTo(TASK_COMPLETE);
        });
    }

    private void choose(QuestClick click, int task, String page) {
        click.progress().advanceTo(task);
        click.open(page);
    }

    private void reward(QuestTalk talk) {
        switch (taskDone(talk)) {
            case HUNT_KETRA_AND_VARKA -> pay(talk.player(), 1, 134038);
            case HUNT_THE_STAKATO_CHIEF -> pay(talk.player(), 3, 210119);
            case HUNT_ANAIS -> pay(talk.player(), 3, 348155);
            default -> {}
        }

        talk.progress().finish();
        talk.open("31340-14.html");
    }

    private int taskDone(QuestTalk talk) {
        final int done = talk.progress().get(DONE);
        if (done != 0) {
            return done;
        }

        // Who was done before the task was kept has only the proof to show.
        if (items.has(talk.player(), SHATTERED_BONES)) {
            return HUNT_KETRA_AND_VARKA;
        }
        if (items.has(talk.player(), CANNIBALISTIC_STAKATO_LDR_CLAW)) {
            return HUNT_THE_STAKATO_CHIEF;
        }
        return items.has(talk.player(), ANAIS_SCROLL) ? HUNT_ANAIS : 0;
    }

    private void pay(Player player, int proofs, long adena) {
        items.give(player, PROOF_OF_CHALLENGE, proofs);
        items.rewardAdena(player, adena);
    }
}
