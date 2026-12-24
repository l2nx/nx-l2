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
package app.l2nx.highfive.scripts.quests.commander;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course the quests against a commander of the enemy tribe take. */
@Component
@RequiredArgsConstructor
public class CommanderCourse {
    private static final int MIN_LEVEL = 75;

    private static final int KILL_THE_COMMANDER = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    public void register(ScriptRegistration on, Commander commander) {
        final QuestRegistration quest = quests.define(on, commander.questId()).items(commander.head());

        quest.start(commander.npc())
                .requires(player -> player.getLevel() >= MIN_LEVEL, commander.page("-03.htm"))
                .requires(player -> items.has(player, commander.alliance()), commander.page("-02.htm"))
                .offer(commander.page("-01.htm"))
                .accept(commander.page("-04.htm"));
        quest.talk(commander.npc()).atStep(KILL_THE_COMMANDER).open(commander.page("-06.html"));
        quest.talk(commander.npc()).atStep(RETURN).run(talk -> showProgress(talk, commander));
        quest.link(commander.npc(), commander.page("-07.html")).atStep(RETURN).run(click -> reward(click, commander));

        quest.kill(commander.monster())
                .atStep(KILL_THE_COMMANDER)
                .byEveryMember()
                .run(kill -> giveTheHead(kill, commander));
    }

    private void showProgress(QuestTalk talk, Commander commander) {
        talk.open(commander.page(items.has(talk.player(), commander.head()) ? "-05.html" : "-06.html"));
    }

    private void giveTheHead(QuestKill kill, Commander commander) {
        items.give(kill.player(), commander.head(), 1);
        kill.progress().advanceTo(RETURN);
    }

    private void reward(QuestClick click, Commander commander) {
        if (items.has(click.player(), commander.head())) {
            items.give(click.player(), commander.reward(), 1);
            quests.rewardExperience(click.player(), 10000, 0);
            click.progress().finishRepeatable();
            click.open(commander.page("-07.html"));
        }
    }
}
