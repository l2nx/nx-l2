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
package app.l2nx.highfive.scripts.quests.errand;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course of the quests that send a player to another NPC, who pays on the spot. */
@Component
@RequiredArgsConstructor
public class ErrandCourse {
    private static final int VISIT_THE_RECEIVER = 1;

    private final Quests quests;
    private final Items items;

    public void register(ScriptRegistration on, Errand errand) {
        final QuestRegistration quest = quests.define(on, errand.questId());
        final int sender = errand.sender();
        final int receiver = errand.receiver();

        quest.start(sender)
                .requires(player -> player.getLevel() >= errand.minLevel(), sender + "-00.htm")
                .offer(sender + "-01.htm")
                .accept(sender + "-02.htm");
        quest.talk(sender).atStep(VISIT_THE_RECEIVER).open(sender + "-03.html");

        quest.talk(receiver).atStep(VISIT_THE_RECEIVER).open(receiver + "-01.html");
        quest.link(receiver, receiver + "-02.html").atStep(VISIT_THE_RECEIVER).run(click -> reward(click, errand));
    }

    private void reward(QuestClick click, Errand errand) {
        if (errand.adena() > 0) {
            items.rewardAdena(click.player(), errand.adena());
        }

        quests.rewardExperience(click.player(), errand.exp(), errand.sp());
        click.progress().finish();
        click.open(errand.receiver() + "-02.html");
    }
}
